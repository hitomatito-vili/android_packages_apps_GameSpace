/*
 * Copyright (C) 2023-2024 the risingOS Android Project           
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.chaldeaprjkt.gamespace.widget;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.ContentObserver;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;

import androidx.annotation.Nullable;
import androidx.recyclerview.widget.DefaultItemAnimator;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import io.chaldeaprjkt.gamespace.R;

public class QuickStartAppView extends LinearLayout {
    private RecyclerView recyclerView;
    private Context mContext;
    private SettingsContentObserver mObserver;
    private boolean mObserverRegistered = false;

    public QuickStartAppView(Context context) {
        super(context);
        init(context);
    }

    public QuickStartAppView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public QuickStartAppView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();
        recyclerView = findViewById(R.id.quick_start_app_list);
        updateAppIcons();
    }

    private void init(Context context) {
        mContext = context;
        mObserver = new SettingsContentObserver(new Handler(Looper.getMainLooper()));
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        if (!mObserverRegistered) {
            mContext.getContentResolver().registerContentObserver(
                    Settings.System.getUriFor("quick_start_apps"), true, mObserver);
            mObserverRegistered = true;
        }
        updateAppIcons();
    }

    private void updateAppIcons() {
        String appPackageNames = Settings.System.getString(mContext.getContentResolver(), "quick_start_apps");
        if (appPackageNames != null && !appPackageNames.isEmpty()) {
            List<String> packages = new ArrayList<>();
            for (String pkg : appPackageNames.split(",")) {
                if (pkg != null && !pkg.trim().isEmpty()) {
                    packages.add(pkg.trim());
                }
            }
            if (!packages.isEmpty()) {
                setupAppIcons(packages.toArray(new String[0]));
                setVisibility(View.VISIBLE);
                return;
            }
        }
        setVisibility(View.GONE);
    }

    private void setupAppIcons(String[] packages) {
        recyclerView.setHasFixedSize(true);
        recyclerView.setItemAnimator(new DefaultItemAnimator());
        LinearLayoutManager mLayoutManage = new LinearLayoutManager(mContext);
        mLayoutManage.setOrientation(RecyclerView.HORIZONTAL);
        recyclerView.setLayoutManager(mLayoutManage);
        recyclerView.setAdapter(new MyRecyclerViewAdapter(recyclerView, Arrays.asList(packages)));
    }

    private void setupAppIcon(ImageView imageView, @Nullable String packageName) {
        if (imageView == null) return;
        if (packageName == null || packageName.isEmpty()) {
            imageView.setVisibility(GONE);
        } else {
            try {
                ApplicationInfo appInfo = mContext.getPackageManager().getApplicationInfo(packageName, 0);
                imageView.setImageDrawable(mContext.getPackageManager().getApplicationIcon(appInfo));
                imageView.setOnClickListener(v -> launchAppInFreeformMode(packageName));
                imageView.setVisibility(VISIBLE);
            } catch (PackageManager.NameNotFoundException e) {
                imageView.setVisibility(GONE);
            }
        }
    }

    private void launchAppInFreeformMode(String packageName) {
        try {
            PackageManager packageManager = mContext.getPackageManager();
            Intent launchIntent = packageManager.getLaunchIntentForPackage(packageName);
            if (launchIntent == null || launchIntent.getComponent() == null) return;

            String activityName = launchIntent.getComponent().getClassName();
            boolean freeformAvailable = false;
            try {
                packageManager.getPackageInfo("com.libremobileos.freeform", 0);
                freeformAvailable = true;
            } catch (PackageManager.NameNotFoundException ignored) {
                freeformAvailable = false;
            }

            if (freeformAvailable) {
                Intent freeformIntent = new Intent("com.libremobileos.freeform.START_FREEFORM")
                        .setPackage("com.libremobileos.freeform")
                        .putExtra("packageName", packageName)
                        .putExtra("activityName", activityName)
                        .putExtra("userId", UserHandle.myUserId());
                mContext.sendBroadcast(freeformIntent);
            } else {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                mContext.startActivity(launchIntent);
            }
        } catch (Exception ignored) {
            // Best effort: quick start must never crash the overlay.
        }
    }

    private class SettingsContentObserver extends ContentObserver {
        SettingsContentObserver(Handler handler) {
            super(handler);
        }
        @Override
        public void onChange(boolean selfChange, Uri uri) {
            super.onChange(selfChange, uri);
            updateAppIcons();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        if (mObserverRegistered) {
            mContext.getContentResolver().unregisterContentObserver(mObserver);
            mObserverRegistered = false;
        }
    }

    public class MyRecyclerViewAdapter extends RecyclerView.Adapter<MyRecyclerViewAdapter.RecyclerHolder> {
        private Context mContext;
        private List<String> dataList = new ArrayList<>();

        public MyRecyclerViewAdapter(RecyclerView recyclerView) {
            this.mContext = recyclerView.getContext();
        }

        public MyRecyclerViewAdapter(RecyclerView recyclerView, List<String> dataList) {
            this.mContext = recyclerView.getContext();
            setData(dataList);
        }

        public void setData(List<String> dataList) {
            if (null != dataList) {
                this.dataList.clear();
                this.dataList.addAll(dataList);
                notifyDataSetChanged();
            }
        }

        @Override
        public RecyclerHolder onCreateViewHolder(ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(mContext).inflate(R.layout.quick_start_app_item, parent, false);
            return new RecyclerHolder(view);
        }

        @Override
        public void onBindViewHolder(RecyclerHolder holder, int position) {
            setupAppIcon(holder.imageView, dataList.get(position));
        }

        @Override
        public int getItemCount() {
            return dataList.size();
        }

        class RecyclerHolder extends RecyclerView.ViewHolder {
            ImageView imageView;

            private RecyclerHolder(View itemView) {
                super(itemView);
                imageView = itemView.findViewById(R.id.app_icon);
                imageView.setVisibility(VISIBLE);
            }
        }
    }
}
