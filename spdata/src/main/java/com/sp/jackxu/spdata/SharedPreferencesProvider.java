package com.sp.jackxu.spdata;

import android.annotation.TargetApi;
import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.content.UriMatcher;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Build;
import android.os.Looper;
import android.support.annotation.NonNull;
import android.text.TextUtils;

/**
 *
 */
public abstract class SharedPreferencesProvider extends ContentProvider {
    public static final String TAG = "SharedPreferencesProvider";
    public static final String AUTHORITIES_END = ".data.SharedPreferencesProvider";
    private static final int MATCH_PREFERENCES = 1;
    public static final String TITLE_KEY = "key";
    public static final String TITLE_VALUE = "value";
    public static final String PARAM_FILE_NAME = "filename";
    public static final String PARAM_KEY = "key";
    public static final String PARAM_CLASS = "class";

    private final UriMatcher MATCHER = new UriMatcher(
            UriMatcher.NO_MATCH);

    @TargetApi(Build.VERSION_CODES.M)
    public SharedPreferencesProvider() {
        super();
    }

    /**
     *
     * @param context
     * @return
     */
    public static Uri getReadWriteUri(Context context) {
        return Uri.parse("content://" + getAuthorities(context) + "/");
    }

    public static Uri getNotifyUri(Context context, String fileName, String key) {
        return getNotifyUri(context, fileName, key, null);
    }

    public static Uri getNotifyUri(Context context, String fileName, String key, String className) {
        return Uri.parse(String.format("content://%s/?%s=%s&%s=%s&%s=%s", getAuthorities(context), PARAM_FILE_NAME, (fileName == null ? "" : (fileName)), PARAM_KEY, (key == null ? "" : key), PARAM_CLASS, (className == null ? "" : className)));
    }

    public static final String getAuthorities(Context context) {
        return context.getPackageName() + AUTHORITIES_END;
    }

    @Override
    public boolean onCreate() {
        MATCHER.addURI(getAuthorities(getContext()), null, MATCH_PREFERENCES);
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs,
                        String sortOrder) {
        return query(uri);
    }

    public Cursor query(Uri uri) {

        if (MATCHER.match(uri) == MATCH_PREFERENCES) {
            MatrixCursor cursor = new MatrixCursor(new String[]{TITLE_KEY, TITLE_VALUE});
            String fileName = uri.getQueryParameter(PARAM_FILE_NAME);
            String key = uri.getQueryParameter(PARAM_KEY);
            String className = uri.getQueryParameter(PARAM_CLASS);

            Object value = getSPManager().getObject(fileName, key, null, className);
            getSPManager().logD(TAG, "query uri:" + uri + " name:" +
                    uri.getQueryParameter("name") + " key:" + uri.getQueryParameter("key") +
                    "uiThread:" + (Thread.currentThread().getId() == Looper.getMainLooper().getThread().getId()) +
                    " value:" + value+" file:"+fileName+" constants:"+getSPManager().contains(fileName, key));

            if (value != null) {
                if (value instanceof Boolean) {
                    short shortValue = ((Boolean) value) ? ((short) 1) : ((short) 0);
                    cursor.addRow(new Object[]{key, shortValue});
                } else {
                    cursor.addRow(new Object[]{key, value});
                }
            }

            return cursor;
        }
        return null;
    }

    @Override
    public String getType(Uri uri) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        update(uri, values, null, null);
        return uri;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        if (MATCHER.match(uri) == MATCH_PREFERENCES) {
            String fileName = uri.getQueryParameter(PARAM_FILE_NAME);
            String key = uri.getQueryParameter(PARAM_KEY);
            if (TextUtils.isEmpty(key)) {
                //ipc删除整个文件，不知到文件中包含哪些key，因此仍然需要通知ipc
                getSPManager().remove(fileName, key, true);
            } else {
                getSPManager().remove(fileName, key, false);
            }
        }
        return 0;
    }

    @Override
    public int update(final Uri uri, final ContentValues values, String selection, String[] selectionArgs) {
        return update(uri, values);
    }

    public int update(Uri uri, ContentValues values) {
        if (values == null) {
            return -1;
        }
        if (MATCHER.match(uri) == MATCH_PREFERENCES) {
            String fileName = uri.getQueryParameter(PARAM_FILE_NAME);
            for (String key : values.keySet()) {
                Object value = values.get(key);
                getSPManager().putObject(fileName, key, value, false);
                getSPManager().logD(TAG, "putObject fileName:" + fileName + " key:" + key + " value:" + value+" thread:"+(Thread.currentThread().getId()==Looper.getMainLooper().getThread().getId()));
            }
            return values.size();
        }
        return 0;
    }

    public static String getKey(@NonNull Uri uri) {
        return uri.getQueryParameter(PARAM_KEY);
    }

    public static String getFileName(@NonNull Uri uri) {
        return uri.getQueryParameter(PARAM_FILE_NAME);
    }

    public @NonNull abstract SPManager getSPManager();
}