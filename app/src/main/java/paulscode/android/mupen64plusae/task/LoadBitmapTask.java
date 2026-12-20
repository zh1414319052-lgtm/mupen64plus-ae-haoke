/*
 * Mupen64PlusAE, an N64 emulator for the Android platform
 * 
 * Copyright (C) 2015 Paul Lamb
 * 
 * This file is part of Mupen64PlusAE.
 * 
 * Mupen64PlusAE is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 * 
 * Mupen64PlusAE is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY;
 * without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * 
 * You should have received a copy of the GNU General Public License along with Mupen64PlusAE. If
 * not, see <http://www.gnu.org/licenses/>.
 * 
 * Authors: fzurita
 */
package paulscode.android.mupen64plusae.task;

import java.io.File;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.BitmapDrawable;
import android.text.TextUtils;
import android.util.LruCache;
import android.widget.ImageView;

import paulscode.android.mupen64plusae.util.FileUtil;

@SuppressWarnings({"unused", "RedundantSuppression"})
public class LoadBitmapTask
{
    private static final int MAX_CACHE_BYTES = 16 * 1024 * 1024;
    private static final LruCache<String, Bitmap> sBitmapCache = createBitmapCache();

    private static LruCache<String, Bitmap> createBitmapCache() {
        long maxMemory = Runtime.getRuntime().maxMemory();
        int cacheSize = (int) Math.min(MAX_CACHE_BYTES, Math.max(2 * 1024 * 1024, maxMemory / 16));
        return new LruCache<String, Bitmap>(cacheSize) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value != null ? value.getAllocationByteCount() : 0;
            }
        };
    }

    private final ExecutorService mExecutorService;
    private final HashMap<Integer, LoadBitmapRunnable> mPendingJobs = new HashMap<>();
    private final HashMap<Integer, Future<?>> mPendingFutures = new HashMap<>();
    private final WeakReference<Activity> mActivity;

    class LoadBitmapRunnable implements Runnable {

        private volatile boolean mCancel = false;
        private final String mBitmapPath;
        private final WeakReference<ImageView> mArtView;
        private final int mTargetWidth;
        private final int mTargetHeight;

        public LoadBitmapRunnable(String bitmapPath, ImageView artView, int targetWidth, int targetHeight)
        {
            mBitmapPath = bitmapPath;
            mArtView = new WeakReference<>(artView);
            mTargetWidth = targetWidth;
            mTargetHeight = targetHeight;
        }

        @Override
        public void run() {
            Activity tempActivity = mActivity.get();
            if (tempActivity == null || tempActivity.isFinishing() || tempActivity.isDestroyed()) {
                return;
            }
            if (Thread.currentThread().isInterrupted() || mCancel || TextUtils.isEmpty(mBitmapPath)) {
                return;
            }

            final String cacheKey = mBitmapPath + "@" + mTargetWidth + "x" + mTargetHeight;
            Bitmap decoded = sBitmapCache.get(cacheKey);
            if (decoded == null) {
                File imageFile = new File(mBitmapPath);
                if (!imageFile.exists()) {
                    return;
                }
                long imageSizeBytes = imageFile.length();
                final long maxImageSizeBytes = 1024L * 1024L * 20L;
                if (imageSizeBytes > 0 && imageSizeBytes < maxImageSizeBytes && FileUtil.isFileImage(imageFile)) {
                    decoded = decodeSampledBitmap(mBitmapPath, mTargetWidth, mTargetHeight);
                    if (decoded != null) {
                        sBitmapCache.put(cacheKey, decoded);
                    }
                }
            }

            if (decoded == null || Thread.currentThread().isInterrupted() || mCancel) {
                return;
            }

            final BitmapDrawable finalArtBitmap = new BitmapDrawable(tempActivity.getResources(), decoded);
            tempActivity.runOnUiThread(() -> {
                if (!mCancel && !tempActivity.isFinishing() && !tempActivity.isDestroyed()) {
                    ImageView tempArtView = mArtView.get();
                    if (tempArtView != null && mBitmapPath.equals(tempArtView.getTag())) {
                        tempArtView.setImageDrawable(finalArtBitmap);
                        tempArtView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                    }
                }
            });
        }

        public void cancel()
        {
            mCancel = true;
        }
    }

    private static Bitmap decodeSampledBitmap(String path, int reqWidth, int reqHeight) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null;
        }

        BitmapFactory.Options opts = new BitmapFactory.Options();
        opts.inSampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, reqWidth, reqHeight);
        try {
            return BitmapFactory.decodeFile(path, opts);
        } catch (OutOfMemoryError ignored) {
            opts.inSampleSize = Math.max(opts.inSampleSize * 2, 2);
            try {
                return BitmapFactory.decodeFile(path, opts);
            } catch (OutOfMemoryError ignoredAgain) {
                return null;
            }
        }
    }

    private static int calculateInSampleSize(int width, int height, int reqWidth, int reqHeight) {
        int inSampleSize = 1;
        if (reqWidth > 0 && reqHeight > 0 && (height > reqHeight || width > reqWidth)) {
            final int halfHeight = height / 2;
            final int halfWidth = width / 2;
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2;
            }
        }
        return inSampleSize;
    }

    public LoadBitmapTask(Activity context)
    {
        mExecutorService = Executors.newFixedThreadPool(3);
        mActivity = new WeakReference<>(context);
    }

    public void Shutdown()
    {
        for (LoadBitmapRunnable job : mPendingJobs.values()) {
            if (job != null) {
                job.cancel();
            }
        }
        mPendingJobs.clear();
        for (Future<?> f : mPendingFutures.values()) {
            if (f != null) {
                f.cancel(true);
            }
        }
        mPendingFutures.clear();
        mExecutorService.shutdownNow();
    }

    public void loadInBackGround(int itemId, String bitmapPath, ImageView artView)
    {
        loadInBackGround(itemId, bitmapPath, artView, 0, 0);
    }

    public void loadInBackGround(int itemId, String bitmapPath, ImageView artView, int targetWidth, int targetHeight)
    {
        if (artView == null || TextUtils.isEmpty(bitmapPath) || mExecutorService.isShutdown()) {
            return;
        }
        artView.setTag(bitmapPath);

        // Fast-path memory cache hit directly on UI thread to avoid placeholder flash during fast scroll
        String cacheKey = bitmapPath + "@" + targetWidth + "x" + targetHeight;
        Bitmap cached = sBitmapCache.get(cacheKey);
        Activity tempActivity = mActivity.get();
        if (cached != null && tempActivity != null) {
            artView.setImageDrawable(new BitmapDrawable(tempActivity.getResources(), cached));
            artView.setScaleType(ImageView.ScaleType.FIT_CENTER);
            return;
        }

        LoadBitmapRunnable loadRunnable = new LoadBitmapRunnable(bitmapPath, artView, targetWidth, targetHeight);
        Future<?> future = mExecutorService.submit(loadRunnable);
        mPendingJobs.put(itemId, loadRunnable);
        mPendingFutures.put(itemId, future);
    }

    public void cancel(int itemId) {
        LoadBitmapRunnable pendingJob = mPendingJobs.remove(itemId);
        if (pendingJob != null) {
            pendingJob.cancel();
        }

        Future<?> future = mPendingFutures.remove(itemId);
        if (future != null) {
            future.cancel(true);
        }
    }
}
