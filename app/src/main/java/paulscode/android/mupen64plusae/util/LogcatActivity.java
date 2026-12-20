package paulscode.android.mupen64plusae.util;

import android.content.Context;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.widget.Button;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import paulscode.android.mupen64plusae.ActivityHelper;
import paulscode.android.mupen64plusae.R;

public class LogcatActivity extends AppCompatActivity
{
    private Button mCancelButton;
    private Button mShareButton;
    private TextView mLogText;
    private ScrollView mTextScroll;
    private String mLogTextString = null;
    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private static final String TEXT_KEY = "TEXT_KEY";
    private static final String TEXT_SCROLL = "TEXT_SCROLL";

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(LocaleContextWrapper.wrap(newBase));
    }

    @Override
    protected void onCreate( Bundle savedInstanceState )
    {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.logcat_activity);

        mTextScroll = findViewById( R.id.logcatScroll );
        mLogText = findViewById( R.id.logcatText );
        mCancelButton = findViewById( R.id.logcatCancel );
        mShareButton = findViewById( R.id.logcatShare );

        if(savedInstanceState != null)
        {
            mLogTextString = savedInstanceState.getString(TEXT_KEY);

            final int[] position = savedInstanceState.getIntArray(TEXT_SCROLL);
            if(position != null)
                mTextScroll.post(() -> mTextScroll.scrollTo(position[0], position[1]));
        }

        if(mLogTextString == null)
        {
            mLogText.setText(R.string.logcat_loading);
            mShareButton.setEnabled(false);
            new Thread(() -> {
                String loaded = DeviceUtil.getLogCat();
                if (loaded == null) {
                    loaded = "";
                }
                loaded = loaded.replace("]\n", "]: ").replace("\r\n", "\n");
                final int maxLen = 200 * 1024;
                if (loaded.length() > maxLen) {
                    loaded = loaded.substring(loaded.length() - maxLen);
                }
                final String finalLog = loaded;
                mHandler.post(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        mLogTextString = finalLog;
                        mLogText.setText(mLogTextString);
                        mShareButton.setEnabled(true);
                    }
                });
            }, "LoadLogcat").start();
        }
        else
        {
            mLogText.setText(mLogTextString);
        }

        mCancelButton.setOnClickListener(v -> LogcatActivity.this.finish());

        mShareButton.setOnClickListener(v -> {
            if (mLogTextString != null) {
                ActivityHelper.launchPlainText( getBaseContext(), mLogTextString,
                        getText( R.string.actionShare_title ));
            }
        });
    }

    @Override
    protected void onDestroy()
    {
        super.onDestroy();
        mHandler.removeCallbacksAndMessages(null);
    }
    
    @Override
    public void onSaveInstanceState( @NonNull Bundle savedInstanceState )
    {
        if( mLogTextString != null )
            savedInstanceState.putString(TEXT_KEY, mLogTextString);

        if(mTextScroll != null)
            savedInstanceState.putIntArray(TEXT_SCROLL, new int[]{ mTextScroll.getScrollX(), mTextScroll.getScrollY()});

        super.onSaveInstanceState( savedInstanceState );
    }
}
