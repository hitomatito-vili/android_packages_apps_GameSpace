package io.chaldeaprjkt.gamespace.preferences;

import android.content.Context;
import android.content.DialogInterface;
import android.os.Bundle;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.preference.PreferenceDialogFragmentCompat;
import androidx.preference.PreferenceManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import io.chaldeaprjkt.gamespace.R;
import io.chaldeaprjkt.gamespace.data.AppSettings;

public class PanelTilesPreferenceDialogFragment extends PreferenceDialogFragmentCompat {

    private final List<String> tileKeys = new ArrayList<>(PanelTilesPreference.DEFAULT_TILES);
    private boolean[] checked;

    public static PanelTilesPreferenceDialogFragment newInstance(String key) {
        final PanelTilesPreferenceDialogFragment fragment = new PanelTilesPreferenceDialogFragment();
        final Bundle b = new Bundle(1);
        b.putString(ARG_KEY, key);
        fragment.setArguments(b);
        return fragment;
    }

    @Override
    protected void onPrepareDialogBuilder(@NonNull AlertDialog.Builder builder) {
        super.onPrepareDialogBuilder(builder);
        Context context = getContext();
        if (context == null) return;

        String orderRaw = PreferenceManager.getDefaultSharedPreferences(context)
                .getString(AppSettings.KEY_PANEL_TILE_ORDER, "");
        if (orderRaw != null && !orderRaw.isEmpty()) {
            List<String> order = Arrays.asList(orderRaw.split(","));
            tileKeys.sort((a, b) -> {
                int ia = order.indexOf(a);
                int ib = order.indexOf(b);
                if (ia == -1) ia = Integer.MAX_VALUE;
                if (ib == -1) ib = Integer.MAX_VALUE;
                if (ia != ib) return Integer.compare(ia, ib);
                return a.compareTo(b);
            });
        }

        Set<String> disabled = PreferenceManager.getDefaultSharedPreferences(context)
                .getStringSet(AppSettings.KEY_PANEL_DISABLED_TILES, new HashSet<>());
        if (disabled == null) disabled = new HashSet<>();

        String[] labels = new String[tileKeys.size()];
        checked = new boolean[tileKeys.size()];
        for (int i = 0; i < tileKeys.size(); i++) {
            String key = tileKeys.get(i);
            labels[i] = labelFor(context, key);
            checked[i] = !disabled.contains(key);
        }

        final Set<String> disabledRef = new HashSet<>(disabled);
        builder.setTitle(R.string.panel_tiles_title)
                .setMultiChoiceItems(labels, checked, (dialog, which, isChecked) -> {
                    checked[which] = isChecked;
                    String key = tileKeys.get(which);
                    if (isChecked) disabledRef.remove(key);
                    else disabledRef.add(key);
                })
                .setNeutralButton(R.string.panel_tiles_reset, (dialog, which) -> {
                    PreferenceManager.getDefaultSharedPreferences(context).edit()
                            .remove(AppSettings.KEY_PANEL_DISABLED_TILES)
                            .remove(AppSettings.KEY_PANEL_TILE_ORDER)
                            .apply();
                })
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    Set<String> disabledResult = new HashSet<>();
                    StringBuilder order = new StringBuilder();
                    for (int i = 0; i < tileKeys.size(); i++) {
                        String key = tileKeys.get(i);
                        if (!checked[i]) disabledResult.add(key);
                        if (order.length() > 0) order.append(",");
                        order.append(key);
                    }
                    PreferenceManager.getDefaultSharedPreferences(context).edit()
                            .putStringSet(AppSettings.KEY_PANEL_DISABLED_TILES, disabledResult)
                            .putString(AppSettings.KEY_PANEL_TILE_ORDER, order.toString())
                            .apply();
                })
                .setNegativeButton(android.R.string.cancel, null);
    }

    private String labelFor(Context context, String key) {
        String name = key.replace("Tile", "");
        // Split CamelCase
        String spaced = name.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase();
        int resId = context.getResources().getIdentifier("tile_" + spaced, "string", context.getPackageName());
        if (resId != 0) return context.getString(resId);
        return name;
    }

    @Override
    public void onDialogClosed(boolean positiveResult) {
    }
}
