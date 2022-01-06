package com.puteffort.callrecords.utils;

import android.media.MediaMetadataRetriever;
import android.util.Log;

import java.io.File;

public class Utils {
    private static final String[] months = {"Jan", "Feb", "Mar", "Apr", "May", "Jun",
                                    "July", "Aug", "Sep", "Oct", "Nov", "Dec"};

    public static String getFormattedDuration(int[] duration) {
        StringBuilder stringBuilder = new StringBuilder();
        if (duration[0] > 0)
            stringBuilder.append(duration[0]).append("h ");
        stringBuilder.append(duration[1]).append("m ")
                .append(duration[2]).append("s");
        return stringBuilder.toString();
    }

    public static String getFormattedDate(int[] date) {
        return date[0] + " " + months[date[1] - 1] + " " + date[2];
    }

    public static int[] getDuration(File file) {
        MediaMetadataRetriever mediaMetadataRetriever = new MediaMetadataRetriever();
        mediaMetadataRetriever.setDataSource(file.getAbsolutePath());
        String durationStr = mediaMetadataRetriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
        Log.d("duration", durationStr);
        long milliSeconds = Long.parseLong(durationStr);

        int hours = (int) (milliSeconds / 3600000); // 1000 * 60 * 60 = 3600000
        int minutes = (int) (milliSeconds % 3600000) / 60000; // 1000 * 60 = 60000
        int seconds = (int) ((milliSeconds % 3600000) % 60000 / 1000);
        return new int[] {hours, minutes, seconds};
    }
}
