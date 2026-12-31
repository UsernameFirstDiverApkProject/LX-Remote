package com.qianshui.lxremote;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class SetupActivity extends Activity {

    private TextView status;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(0xFF0B1220);
        int p = (int) (18 * getResources().getDisplayMetrics().density);
        box.setPadding(p, p * 2, p, p);

        TextView title = new TextView(this);
        title.setText("LX远程 · 专用端");
        title.setTextColor(Color.WHITE);
        title.setTextSize(20);
        title.setGravity(Gravity.CENTER);
        box.addView(title);

        TextView desc = new TextView(this);
        desc.setText("LX 终端远程连接的专用端：桌面不显示图标，体积很小。\n\n开启方式：打开系统「无障碍」→ 已下载的应用 → LX远程 专用端 → 开启。\n开启后本机自动在局域网等待 LX 终端连接，默认配对码 2468（会随广播自动发给控制端）。\n支持：实时画面、远程截图、远程点击/滑动、返回/主页/多任务、普通权限指令回执。\n不能当终端使用。");
        desc.setTextColor(0xFFB9C4D4);
        desc.setTextSize(13);
        desc.setLineSpacing(0, 1.25f);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.topMargin = p;
        box.addView(desc, dlp);

        status = new TextView(this);
        status.setTextColor(0xFF78C8FF);
        status.setTextSize(13);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2);
        slp.topMargin = p;
        box.addView(status, slp);

        Button open = new Button(this);
        open.setText("打开无障碍设置");
        open.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                try {
                    startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
                } catch (Throwable ignored) {
                }
            }
        });
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(-1, -2);
        olp.topMargin = p;
        box.addView(open, olp);
        setContentView(box);
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        DedicatedServer s = DedicatedServer.get();
        if (s.isRunning()) {
            int[] sz = new int[]{0, 0};
            status.setText("状态：已就绪 · " + s.address() + " · 配对码 " + String.format(java.util.Locale.US, "%04d", s.pin())
                    + (s.isConnected() ? " · 正在被控制" : " · 等待 LX 终端连接"));
        } else {
            status.setText("状态：未就绪（请先在 设置 → 无障碍 中开启「LX远程 专用端」）");
        }
    }
}
