package com.sp.jackxu.customsp;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

import com.sp.jackxu.spdata.JSPManager;
import com.sp.jackxu.spdata.common.CommonConfig;

public class MainActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        CommonConfig.init(getApplication(), 1, 1);
        JSPManager.getInstance().init(getApplicationContext());
        TextView textView = findViewById(R.id.textView);
        JSPManager.getInstance().putString("name", "Jack");
        textView.setText(JSPManager.getInstance().getString("name"));

    }
}
