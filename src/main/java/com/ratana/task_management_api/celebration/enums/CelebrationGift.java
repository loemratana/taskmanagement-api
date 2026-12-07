package com.ratana.task_management_api.celebration.enums;

/** Small virtual gifts sent with a wish (shown as stickers in the app). */
public enum CelebrationGift {
    CAKE("🎂", "a cake"),
    FLOWERS("💐", "flowers"),
    COFFEE("☕", "a coffee"),
    BALLOON("🎈", "balloons"),
    TROPHY("🏆", "a trophy"),
    HEART("❤️", "a heart"),
    CLAP("👏", "applause"),
    STAR("⭐", "a star");

    private final String emoji;
    private final String label;

    CelebrationGift(String emoji, String label) {
        this.emoji = emoji;
        this.label = label;
    }

    public String emoji() {
        return emoji;
    }

    public String label() {
        return label;
    }
}
