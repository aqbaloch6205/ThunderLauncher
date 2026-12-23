package com.thunder.launcher.hook;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;

/** Declared in the launcher's manifest (authority com.android.badge); the logic lives in the Thunder Launcher app. */
public final class BadgeProvider extends ContentProvider {
    @Override public boolean onCreate() { return true; }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        Context ctx = getContext();
        if (ctx == null) return null;
        return (Bundle) ThunderHooks.call(-1, "badgeCall",
                new Class<?>[] {Context.class, String.class, int.class, String.class, String.class, Bundle.class},
                new Object[] {ctx, getCallingPackage(), Binder.getCallingUserHandle().hashCode(), method, arg, extras});
    }

    @Override public Cursor query(Uri u, String[] p, String s, String[] a, String o) { return null; }
    @Override public String getType(Uri u) { return null; }
    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
