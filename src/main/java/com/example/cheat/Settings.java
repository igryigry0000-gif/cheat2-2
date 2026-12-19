package com.example.cheat;

public class Settings {
    public static boolean aim = false;
    public static boolean aura = false;
    public static boolean esp = false;

    public static float range = 4.2f;
    public static float espRange = 48f;
    public static float aimSmooth = 1.0f;

    public static int rotMode = 0;         // 0 мгновенная, 1 плавная, 2 Neural
    public static float turnSpeed = 30f;   // макс. градусов за тик
    public static final String[] ROT_NAMES = {"Мгновенная", "Плавная", "Neural"};

    public static int targetMode = 0;
    public static final String[] TARGET_NAMES = {"Все", "Игроки", "Мобы"};
}
