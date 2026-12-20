package paulscode.android.mupen64plusae.dialog;

import android.app.Dialog;
import android.content.SharedPreferences;
import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog.Builder;
import androidx.fragment.app.DialogFragment;
import androidx.preference.PreferenceManager;

import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.text.WordUtils;

import java.util.Locale;

import paulscode.android.mupen64plusae.ActivityHelper;
import paulscode.android.mupen64plusae.R;
import paulscode.android.mupen64plusae.util.LocaleContextWrapper;

public class LocaleDialog extends DialogFragment
{
    public static final String KEY_LOCALE_OVERRIDE = "localeOverride";
    public static final String DEFAULT_LOCALE_OVERRIDE = "";
    private static final String STATE_TITLE = "STATE_TITLE";

    private SharedPreferences mPreferences;
    private String mLocaleCode;
    private String[] mLocaleNames;
    private String[] mLocaleCodes;

    public static LocaleDialog newInstance(String title)
    {
        LocaleDialog frag = new LocaleDialog();
        Bundle args = new Bundle();
        args.putString(STATE_TITLE, title);

        frag.setArguments(args);
        return frag;
    }

    private Locale createLocale( String code )
    {
        if (code == null || code.isEmpty()) {
            return null;
        }
        String languageTag = code.replace('_', '-');
        return Locale.forLanguageTag(languageTag);
    }

    private void createLocales(){
        mPreferences = PreferenceManager.getDefaultSharedPreferences( requireContext() );
        mLocaleCode = mPreferences.getString( KEY_LOCALE_OVERRIDE, DEFAULT_LOCALE_OVERRIDE );
        if (mLocaleCode == null) {
            mLocaleCode = DEFAULT_LOCALE_OVERRIDE;
        }

        final Locale[] availableLocales = Locale.getAvailableLocales();
        String[] values = requireContext().getResources().getStringArray( R.array.localeOverride_values );
        String[] entries = new String[values.length];
        for( int i = values.length - 1; i > 0; i-- )
        {
            final Locale locale = createLocale( values[i] );

            if( "zh_CN".equalsIgnoreCase( values[i] ) )
            {
                entries[i] = "简体中文";
            }
            else if( locale != null && ArrayUtils.contains( availableLocales, locale ) )
            {
                entries[i] = WordUtils.capitalize( locale.getDisplayName( locale ) );
            }
            else
            {
                entries = ArrayUtils.remove( entries, i );
                values = ArrayUtils.remove( values, i );
            }
        }
        entries[0] = requireContext().getString( R.string.localeOverride_entrySystemDefault );
        values[0] = DEFAULT_LOCALE_OVERRIDE;

        mLocaleNames = entries;
        mLocaleCodes = values;
    }

    @NonNull
    @Override
    public Dialog onCreateDialog(Bundle savedInstanceState)
    {
        final String title = getArguments() != null ? getArguments().getString(STATE_TITLE) : "";

        createLocales();

        Builder builder = new Builder(requireActivity());
        builder.setTitle(title);
        builder.setNegativeButton(android.R.string.cancel, null);
        int currentIndex = ArrayUtils.indexOf( mLocaleCodes, mLocaleCode );
        if (currentIndex < 0) {
            currentIndex = 0;
        }
        final int initialIndex = currentIndex;
        builder.setSingleChoiceItems( mLocaleNames, initialIndex, (dialog, which) -> {
            dialog.dismiss();
            if( which >= 0 && which != initialIndex )
            {
                String selectedCode = mLocaleCodes[which];
                LocaleContextWrapper.setLocaleCode(selectedCode);
                mPreferences.edit().putString( KEY_LOCALE_OVERRIDE, selectedCode ).apply();
                try{
                    requireActivity().finishAffinity();
                } catch(Exception e ){ e.printStackTrace(); }
                ActivityHelper.startSplashActivity(requireActivity());
            }
        });
        builder.setPositiveButton(null, null);

        return builder.create();
    }
}
