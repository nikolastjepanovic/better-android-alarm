package app.budilica;

import android.app.Application;
import android.content.res.Configuration;

public class App extends Application {
    @Override
    public void onCreate() {
        super.onCreate();
        L.init(this);
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        L.init(this);
    }
}
