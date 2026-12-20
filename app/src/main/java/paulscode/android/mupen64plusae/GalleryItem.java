/*
 * Mupen64PlusAE, an N64 emulator for the Android platform
 * 
 * Copyright (C) 2013 Paul Lamb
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
 * Authors: littleguy77
 */
package paulscode.android.mupen64plusae;

import android.app.Activity;
import android.content.Context;
import android.graphics.Outline;
import android.graphics.drawable.BitmapDrawable;
import android.provider.Settings;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import android.net.Uri;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.View.OnClickListener;
import android.view.View.OnLongClickListener;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.DecelerateInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.lang.ref.WeakReference;
import java.util.Comparator;
import java.util.List;

import paulscode.android.mupen64plusae.task.LoadBitmapTask;
import paulscode.android.mupen64plusae.util.CountryCode;
import paulscode.android.mupen64plusae.util.LibraryMetadataStore;
import paulscode.android.mupen64plusae.util.N64ChineseTitles;

@SuppressWarnings("WeakerAccess")
public class GalleryItem
{
    public final String md5;
    public final String crc;
    public final String headerName;
    public final CountryCode countryCode;
    public final String goodName;
    public final String displayName;
    public final String artPath;
    public final int lastPlayed;
    public final String romUri;
    public final String zipUri;
    public final WeakReference<Context> context;
    public final boolean isHeading;
    public BitmapDrawable artBitmap;
    public final float scale;
    public final String chineseTitle;
    public final boolean showChineseTitle;
    public final boolean isFavorite;
    public final long playSeconds;
    private final String cachedLabel;
    private final String primaryLabel;
    private final String secondaryLabel;
    private final String formattedPlayTime;

    public GalleryItem(Context context, String md5, String crc, String headerName, CountryCode countryCode, String goodName,
                       String displayName, String romUri, String zipUri, String artPath, int lastPlayed, float scale )
    {
        this(context, md5, crc, headerName, countryCode, goodName, displayName, romUri, zipUri, artPath, lastPlayed, scale,
                null, false, false, 0L);
    }

    public GalleryItem(Context context, String md5, String crc, String headerName, CountryCode countryCode, String goodName,
                       String displayName, String romUri, String zipUri, String artPath, int lastPlayed, float scale,
                       String chineseTitle, boolean showChineseTitle, boolean isFavorite, long playSeconds )
    {
        this.md5 = md5;
        this.crc = crc;
        this.headerName = headerName;
        this.countryCode = countryCode;
        this.goodName = goodName;
        this.displayName = displayName;
        this.context = new WeakReference<>(context);
        this.artPath = artPath;
        this.artBitmap = null;
        this.lastPlayed = lastPlayed;
        this.isHeading = false;
        this.scale = scale;
        this.romUri = romUri;
        this.zipUri = zipUri;
        this.chineseTitle = chineseTitle;
        this.showChineseTitle = showChineseTitle;
        this.isFavorite = isFavorite;
        this.playSeconds = Math.max(0L, playSeconds);
        this.cachedLabel = computeLabel(context, goodName, displayName, romUri);
        boolean useChinesePrimary = showChineseTitle && !TextUtils.isEmpty(chineseTitle) && N64ChineseTitles.isChineseUi(context);
        if (useChinesePrimary && !chineseTitle.equalsIgnoreCase(this.cachedLabel)) {
            this.primaryLabel = chineseTitle;
            this.secondaryLabel = this.cachedLabel;
        } else {
            this.primaryLabel = this.cachedLabel;
            this.secondaryLabel = "";
        }
        this.formattedPlayTime = LibraryMetadataStore.formatPlayTime(context, this.playSeconds);
    }
    
    GalleryItem( Context context, String headingName)
    {
        this.goodName = headingName;
        this.displayName = headingName;
        this.context = new WeakReference<>(context);
        this.isHeading = true;
        this.md5 = "";
        this.crc = "";
        this.headerName = "";
        this.countryCode = CountryCode.UNKNOWN;
        this.artPath = "";
        this.artBitmap = null;
        this.lastPlayed = 0;
        this.romUri = null;
        this.zipUri = null;
        this.scale = 1.0f;
        this.chineseTitle = null;
        this.showChineseTitle = false;
        this.isFavorite = false;
        this.playSeconds = 0L;
        this.cachedLabel = headingName != null ? headingName : "";
        this.primaryLabel = this.cachedLabel;
        this.secondaryLabel = "";
        this.formattedPlayTime = "";
    }

    public String getPrimaryTitle() {
        return primaryLabel;
    }

    public String getSecondaryTitle() {
        return secondaryLabel;
    }

    public String getFormattedPlayTime() {
        return formattedPlayTime;
    }

    private static String computeLabel(Context ctx, String goodName, String displayName, String romUri) {
        if (!TextUtils.isEmpty(displayName)) {
            return displayName;
        }
        if (!TextUtils.isEmpty(goodName)) {
            return goodName;
        }
        if (!TextUtils.isEmpty(romUri)) {
            Uri uri = Uri.parse(romUri);
            String lastSegment = uri.getLastPathSegment();
            if (!TextUtils.isEmpty(lastSegment)) {
                int slash = lastSegment.lastIndexOf('/');
                String candidate = slash >= 0 ? lastSegment.substring(slash + 1) : lastSegment;
                int colon = candidate.lastIndexOf(':');
                if (colon >= 0 && colon + 1 < candidate.length()) {
                    candidate = candidate.substring(colon + 1);
                }
                if (!TextUtils.isEmpty(candidate)) {
                    return candidate;
                }
            }
        }
        if (ctx != null) {
            return ctx.getString(R.string.gallery_unknownFile);
        }
        return "Unknown file";
    }
    
    void loadBitmap(Context context)
    {
        if( artBitmap != null )
            return;

        if( !TextUtils.isEmpty( artPath ) && new File( artPath ).exists())
            artBitmap = new BitmapDrawable( context.getResources(), artPath );
    }

    @NonNull
    public String toString()
    {
        return cachedLabel;
    }
    
    public static class NameComparator implements Comparator<GalleryItem>
    {
        @Override
        public int compare( GalleryItem item1, GalleryItem item2 )
        {
            return item1.toString().compareToIgnoreCase( item2.toString() );
        }
    }

    public static class RomFileComparator implements Comparator<GalleryItem>
    {
        @Override
        public int compare( GalleryItem item1, GalleryItem item2 )
        {
            String romFileName1 = item1.romUri != null ? item1.romUri : "";
            String romFileName2 = item2.romUri != null ? item2.romUri : "";

            return romFileName1.compareToIgnoreCase( romFileName2);
        }
    }
    
    public static class RecentlyPlayedComparator implements Comparator<GalleryItem>
    {
        @Override
        public int compare( GalleryItem item1, GalleryItem item2 )
        {
            return item2.lastPlayed - item1.lastPlayed;
        }
    }
    
    public static class ViewHolder extends RecyclerView.ViewHolder implements OnClickListener,
            OnLongClickListener
    {
        public GalleryItem item;
        private final WeakReference<Activity> mActivity;
        final ImageView artView;
        final View artContainer;
        final TextView titleView;
        final TextView subtitleView;
        final TextView playtimeView;
        final TextView favoriteBadgeView;
        final LinearLayout containerLayout;
        final View cardContainer;
        final LinearLayout infoLayout;
        
        ViewHolder( WeakReference<Activity> activity, View view)
        {
            super( view );
            mActivity = activity;
            artView = view.findViewById( R.id.imageArt );
            artContainer = view.findViewById( R.id.artContainer );
            titleView = view.findViewById( R.id.text1 );
            subtitleView = view.findViewById( R.id.textSubtitle );
            playtimeView = view.findViewById( R.id.textPlaytime );
            favoriteBadgeView = view.findViewById( R.id.badgeFavorite );
            containerLayout = view.findViewById( R.id.galleryItem );
            cardContainer = view.findViewById( R.id.cardContainer );
            infoLayout = view.findViewById( R.id.info );
            if (artView != null) {
                final float cornerPx = 9f * view.getResources().getDisplayMetrics().density;
                artView.setOutlineProvider(new ViewOutlineProvider() {
                    @Override
                    public void getOutline(View v, Outline outline) {
                        outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), cornerPx);
                    }
                });
                artView.setClipToOutline(true);
            }
            if (cardContainer != null) {
                final DecelerateInterpolator interp = new DecelerateInterpolator(1.6f);
                view.setOnTouchListener((v, event) -> {
                    if (item == null || item.isHeading) {
                        return false;
                    }
                    float scaleFactor = Settings.Global.getFloat(
                            v.getContext().getContentResolver(),
                            Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
                    if (scaleFactor <= 0f) {
                        return false;
                    }
                    int action = event.getActionMasked();
                    if (action == MotionEvent.ACTION_DOWN) {
                        cardContainer.animate().cancel();
                        cardContainer.animate().scaleX(0.975f).scaleY(0.975f)
                                .setDuration(90L).setInterpolator(interp).start();
                    } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                        cardContainer.animate().cancel();
                        cardContainer.animate().scaleX(1f).scaleY(1f)
                                .setDuration(150L).setInterpolator(interp).start();
                    }
                    return false;
                });
            }
            view.setOnClickListener( this );
            view.setOnLongClickListener( this );
        }
        
        @NonNull
        @Override
        public String toString()
        {
            return item != null ? item.toString() : "";
        }
        
        @Override
        public void onClick( View view )
        {
            Context tempContext = mActivity.get();
            if ( tempContext instanceof GalleryActivity && item != null )
            {
                GalleryActivity activity = (GalleryActivity) tempContext;
                activity.onGalleryItemClick( item );
            }
        }
        
        @Override
        public boolean onLongClick( View view )
        {
            Context tempContext = mActivity.get();

            if ( tempContext instanceof GalleryActivity && item != null )
            {
                GalleryActivity activity = (GalleryActivity) tempContext;
                return activity.onGalleryItemLongClick( item );
            }
            return false;
        }
    }
    
    public static class Adapter extends RecyclerView.Adapter<ViewHolder>
    {
        private final WeakReference<Activity> mActivity;
        private final List<GalleryItem> mObjects;
        private final LoadBitmapTask mLoadBitMapTask;
        private final boolean mOwnsBitmapTask;
        
        public Adapter( Activity activity, List<GalleryItem> objects )
        {
            this(activity, objects, null);
        }

        public Adapter( Activity activity, List<GalleryItem> objects, LoadBitmapTask sharedBitmapTask )
        {
            mActivity = new WeakReference<>(activity);
            mObjects = objects;
            if (sharedBitmapTask != null) {
                mLoadBitMapTask = sharedBitmapTask;
                mOwnsBitmapTask = false;
            } else {
                mLoadBitMapTask = new LoadBitmapTask(activity);
                mOwnsBitmapTask = true;
            }
        }

        public void shutdown()
        {
            if (mOwnsBitmapTask) {
                mLoadBitMapTask.Shutdown();
            }
        }
        
        @Override
        public int getItemCount()
        {
            return mObjects.size();
        }
        
        @Override
        public long getItemId( int position )
        {
            GalleryItem item = mObjects.get(position);
            if (item == null) {
                return position;
            }
            return (item.isHeading ? "H:" + item.displayName : "G:" + item.md5).hashCode();
        }
        
        @Override
        public int getItemViewType( int position )
        {
            return mObjects.get( position ).isHeading ? 1 : 0;
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position )
        {
            if( holder.item != null )
            {
                mLoadBitMapTask.cancel(holder.hashCode());
            }

            View view = holder.itemView;
            GalleryItem item = mObjects.get( position );
            holder.item = item;
            
            if( item != null && holder.titleView != null && holder.artView != null && holder.containerLayout != null )
            {
                holder.titleView.setText( item.getPrimaryTitle() );

                Activity tempActivity = mActivity.get();

                if (tempActivity instanceof GalleryActivity) {
                    GalleryActivity activity = (GalleryActivity) tempActivity;

                    if( item.isHeading )
                    {
                        holder.titleView.setText( item.getPrimaryTitle().toUpperCase() );
                        holder.titleView.setGravity(Gravity.BOTTOM);
                        holder.titleView.setMaxLines(1);
                        view.setClickable( false );
                        view.setLongClickable( false );
                        holder.containerLayout.setPadding( 0, 0, 0, 0 );
                        if (holder.cardContainer != null) {
                            holder.cardContainer.setBackground(null);
                            holder.cardContainer.setElevation(0f);
                            holder.cardContainer.setPadding(0, 0, 0, 0);
                        }
                        int padH = (int) (8 * activity.getResources().getDisplayMetrics().density);
                        int padTop = (int) (14 * activity.getResources().getDisplayMetrics().density);
                        int padBot = (int) (6 * activity.getResources().getDisplayMetrics().density);
                        holder.titleView.setPadding( padH, padTop, padH, padBot );
                        holder.titleView.setTextSize( TypedValue.COMPLEX_UNIT_SP, 12.5f );
                        holder.titleView.setLetterSpacing(0.06f);
                        holder.titleView.setTextColor(activity.getColor(R.color.haoke_text_secondary));
                        holder.artView.setTag(null);
                        if (holder.artContainer != null) {
                            holder.artContainer.setVisibility( View.GONE );
                        } else {
                            holder.artView.setVisibility( View.GONE );
                        }
                        if (holder.subtitleView != null) {
                            holder.subtitleView.setVisibility( View.GONE );
                        }
                        if (holder.playtimeView != null) {
                            holder.playtimeView.setVisibility( View.GONE );
                        }
                        if (holder.favoriteBadgeView != null) {
                            holder.favoriteBadgeView.setVisibility( View.GONE );
                        }
                        if (holder.infoLayout != null) {
                            holder.infoLayout.getLayoutParams().width = ViewGroup.LayoutParams.MATCH_PARENT;
                            holder.infoLayout.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
                        }
                    }
                    else
                    {
                        view.setClickable( true );
                        view.setLongClickable( true );
                        holder.containerLayout.setPadding( activity.galleryHalfSpacing,
                                activity.galleryHalfSpacing, activity.galleryHalfSpacing,
                                activity.galleryHalfSpacing );
                        if (holder.cardContainer != null) {
                            float dp = activity.getResources().getDisplayMetrics().density;
                            int cardPad = (int) (7 * dp);
                            holder.cardContainer.setBackgroundResource(R.drawable.bg_gallery_card);
                            holder.cardContainer.setElevation(2f * dp);
                            holder.cardContainer.setPadding(cardPad, cardPad, cardPad, cardPad);
                            holder.cardContainer.setScaleX(1f);
                            holder.cardContainer.setScaleY(1f);
                        }
                        holder.titleView.setPadding( 0, 0, 0, 0 );
                        holder.titleView.setGravity(Gravity.START | Gravity.TOP);
                        holder.titleView.setMaxLines(2);
                        holder.titleView.setLetterSpacing(0f);
                        holder.titleView.setTextColor(activity.getColor(R.color.haoke_text_primary));
                        holder.titleView.setTextSize( TypedValue.COMPLEX_UNIT_SP, Math.max(11.5f, Math.min(16.0f, 13.0f * item.scale)) );
                        if (holder.artContainer != null) {
                            holder.artContainer.setVisibility( View.VISIBLE );
                        }
                        holder.artView.setVisibility( View.VISIBLE );

                        int targetWidth = activity.galleryWidth;
                        int targetHeight = activity.galleryAspectRatio > 0f
                                ? (int) (activity.galleryWidth / activity.galleryAspectRatio)
                                : targetWidth;

                        if (holder.artContainer != null) {
                            holder.artContainer.getLayoutParams().width = targetWidth;
                            holder.artContainer.getLayoutParams().height = targetHeight;
                        }
                        holder.artView.getLayoutParams().width = targetWidth;
                        holder.artView.getLayoutParams().height = targetHeight;

                        holder.artView.setTag(null);
                        holder.artView.setImageResource( R.drawable.default_coverart );

                        // Load sampled cover art asynchronously (with in-memory LRU cache)
                        mLoadBitMapTask.loadInBackGround(holder.hashCode(), item.artPath, holder.artView, targetWidth, targetHeight);

                        if (holder.favoriteBadgeView != null) {
                            holder.favoriteBadgeView.setVisibility(item.isFavorite ? View.VISIBLE : View.GONE);
                        }

                        if (holder.subtitleView != null) {
                            if (!TextUtils.isEmpty(item.getSecondaryTitle())) {
                                holder.subtitleView.setText(item.getSecondaryTitle());
                                holder.subtitleView.setVisibility(View.VISIBLE);
                            } else {
                                holder.subtitleView.setVisibility(View.GONE);
                            }
                        }

                        if (holder.playtimeView != null) {
                            if (!TextUtils.isEmpty(item.getFormattedPlayTime())) {
                                holder.playtimeView.setText(item.getFormattedPlayTime());
                                holder.playtimeView.setVisibility(View.VISIBLE);
                            } else {
                                holder.playtimeView.setVisibility(View.GONE);
                            }
                        }

                        if (holder.infoLayout != null) {
                            holder.infoLayout.getLayoutParams().width = targetWidth;
                            holder.infoLayout.getLayoutParams().height = ViewGroup.LayoutParams.WRAP_CONTENT;
                        }
                    }
                }
            }
        }
        
        @NonNull
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType )
        {
            Context tempActivity = mActivity.get();
            LayoutInflater inflater = tempActivity != null ? LayoutInflater.from(tempActivity) : LayoutInflater.from(parent.getContext());
            View view = inflater.inflate( R.layout.gallery_item_adapter, parent, false );
            return new ViewHolder( mActivity, view );
        }
    }
}
