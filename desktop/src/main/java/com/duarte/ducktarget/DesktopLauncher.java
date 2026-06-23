package com.duarte.ducktarget;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;

public class DesktopLauncher {
    public static void main(String[] args) {
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Duck Target");
        config.setWindowedMode(1280, 720);
        config.useVsync(true);
        new Lwjgl3Application(new DuckTargetGame(), config);
    }
}

