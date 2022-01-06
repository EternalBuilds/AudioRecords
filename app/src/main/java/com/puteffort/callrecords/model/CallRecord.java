package com.puteffort.callrecords.model;

public class CallRecord {
    private final String name;
    private final String path;

    private boolean checked;

    private final int[] date;
    private final int[] duration;

    public CallRecord(String name, int[] date, int[] duration, String path, boolean checked) {
        this.name = name;
        this.date = date;
        this.duration = duration;
        this.path = path;
        this.checked = checked;
    }

    public CallRecord(String name, String date, int[] duration, String path) {
        this.name = name.trim();
        this.duration = duration;
        this.path = path;
        this.checked = false;

        // Assuming that length of date string is always 6
        if (date.length() == 6) {
            this.date = new int[] {Integer.parseInt(date.substring(4, 6)),
                    Integer.parseInt(date.substring(2, 4)),
                    Integer.parseInt(date.substring(0, 2))};
        } else {
            this.date = new int[]{0, 0, 0};
        }
    }

    public CallRecord getCopy() {
        return new CallRecord(name, date.clone(), duration.clone(), path, checked);
    }

    public boolean equals(CallRecord that) {
        return this.path.equals(that.getPath())
                && this.checked == that.isChecked();
    }

    public String getName() {
        return name;
    }

    public int[] getDate() {
        return date;
    }

    public int[] getDuration() {
        return duration;
    }

    public String getPath() {
        return path;
    }

    public boolean isChecked() {
        return checked;
    }

    public void setChecked(boolean checked) {
        this.checked = checked;
    }
}
