package com.puteffort.callrecords.utils;

import android.content.Context;
import android.media.MediaMetadataRetriever;
import android.util.DisplayMetrics;

import com.puteffort.callrecords.model.CallRecord;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

public class Utils {
    private static final String[] months = {"Jan", "Feb", "Mar", "Apr", "May", "Jun",
                                    "July", "Aug", "Sep", "Oct", "Nov", "Dec"};
    private static final MediaMetadataRetriever mediaMetadataRetriever = new MediaMetadataRetriever();

    public static final String UNKNOWN = "Unknown";

    public static String getFormattedDate(String date) {
        try {
            return Integer.parseInt(date.substring(4, 6)) + " "
                    + months[Integer.parseInt(date.substring(2, 4)) - 1] + " "
                    + Integer.parseInt(date.substring(0, 2));
        } catch (Exception exception) {
            return UNKNOWN;
        }
    }

    public static String getFormattedTime(String time) {
        try {
            int hour = Integer.parseInt(time.substring(0, 2));
            int minutes = Integer.parseInt(time.substring(2, 4));
            String dayTime = (hour >= 12) ? "PM" : "AM";
            if (hour >= 12) hour -= 12;
            if (hour == 0) hour = 12;
            return ((hour < 10) ? "0"+hour : hour) + ":"
                    + ((minutes < 10) ? "0"+minutes : minutes) + " "
                    + dayTime;
        } catch (Exception exception) {
            return UNKNOWN;
        }
    }

    public synchronized static String getFormattedDuration(String path) {
        try {
            mediaMetadataRetriever.setDataSource(path);
            String durationStr = mediaMetadataRetriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION);
            long milliSeconds = Long.parseLong(durationStr);


            int hours = (int) TimeUnit.MILLISECONDS.toHours(milliSeconds);
            int minutes = (int) TimeUnit.MILLISECONDS.toMinutes(milliSeconds) % 60;
            int seconds = (int) TimeUnit.MILLISECONDS.toSeconds(milliSeconds) % 60;

            StringBuilder stringBuilder = new StringBuilder();
            if (hours > 0)
                stringBuilder.append(hours).append("h ");
            stringBuilder.append(minutes).append("m ")
                    .append(seconds).append("s");
            return stringBuilder.toString();
        } catch (Exception e) {
            return UNKNOWN;
        }
    }

    public static int calculateNoOfColumns(Context context, float columnWidthDp) {
        DisplayMetrics displayMetrics = context.getResources().getDisplayMetrics();
        float screenWidthDp = displayMetrics.widthPixels / displayMetrics.density;
        return (int) (screenWidthDp / columnWidthDp + 0.5);
    }

    public static Set<String> getCallRecordPaths(Collection<CallRecord> callRecords) {
        Set<String> paths = new HashSet<>();
        for (CallRecord callRecord: callRecords)
            paths.add(callRecord.getPath());
        return paths;
    }
}
