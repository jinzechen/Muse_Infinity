package com.muse.workspace.mobile;

import android.app.Application;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;
import java.util.Locale;

/** 进程入口：最先安装闪退记录，并在界面创建前应用持久化的三态外观。 */
public final class MuseApp extends Application {
    @Override public void onCreate() {
        super.onCreate();
        Locale.setDefault(Locale.SIMPLIFIED_CHINESE);
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("zh-CN"));
        CrashReport.install(this);
        MobileUi.applyNightMode(this);
        MobileUi.syncSplashNightMode(this);
    }
}
