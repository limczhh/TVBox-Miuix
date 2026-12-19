package com.github.tvbox.osc.receiver;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;

import com.github.tvbox.osc.mobile.MobileMainActivity;

/**
 * @author pj567
 * @date :2021/1/5
 * @description:
 */
public class SearchReceiver extends BroadcastReceiver {
    public static String action = "android.content.movie.search.Action";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (action.equals(intent.getAction()) && intent.getExtras() != null) {
            String title = intent.getExtras().getString("title");
            if (!TextUtils.isEmpty(title)) {
                context.startActivity(MobileMainActivity.createSearchIntent(context, title));
            }
        }
    }
}