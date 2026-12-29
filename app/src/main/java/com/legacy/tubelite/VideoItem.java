package com.legacy.tubelite;

import java.util.Locale;

public class VideoItem {
    public final String videoId;
    public final String title;
    public final String author;
    public final long durationSeconds;

    public VideoItem(String videoId, String title, String author, long durationSeconds) {
        this.videoId = videoId;
        this.title = title;
        this.author = author;
        this.durationSeconds = durationSeconds;
    }

    public String getFormattedDuration() {
        if (durationSeconds <= 0) {
            return "";
        }
        long hours = durationSeconds / 3600;
        long minutes = (durationSeconds % 3600) / 60;
        long seconds = durationSeconds % 60;
        if (hours > 0) {
            return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds);
        }
        return String.format(Locale.US, "%d:%02d", minutes, seconds);
    }
}
