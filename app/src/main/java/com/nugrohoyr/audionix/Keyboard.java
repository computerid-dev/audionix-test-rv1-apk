package com.nugrohoyr.audionix;

import android.content.Context;
import android.view.View;
import android.view.inputmethod.InputMethodManager;

/** Menutup keyboard dan melepas fokus kolom teks, supaya keyboard tidak muncul lagi sendiri. */
public final class Keyboard {
    private Keyboard() {}

    /**
     * @param field kolom teks yang sedang fokus
     * @param root  view induk yang menampung fokus sesudahnya (harus focusableInTouchMode),
     *              kalau tidak, Android memberi fokus balik ke kolom teks yang sama
     */
    public static void release(View field, View root) {
        if (field == null) return;
        Context c = field.getContext();
        InputMethodManager imm = (InputMethodManager) c.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(field.getWindowToken(), 0);
        field.clearFocus();
        if (root != null) {
            root.setFocusableInTouchMode(true);
            root.requestFocus();
        }
    }
}
