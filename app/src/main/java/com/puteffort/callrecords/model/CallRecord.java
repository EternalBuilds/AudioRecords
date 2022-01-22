package com.puteffort.callrecords.model;

import androidx.annotation.NonNull;

import com.puteffort.callrecords.utils.Utils;

public class CallRecord {
    private final String name, path;
    private String date, time;
    private boolean checked;
    private final long size;

    public CallRecord(String fileName, String path, long size) {
        this.name = fetchDetails(fileName);
        this.path = path;
        this.size = size;
        this.checked = false;
    }

    private String fetchDetails(String fileName) {
        String[] chunks = fileName.split("_");
        if (chunks.length > 1) { // Index 1 exists
            date = chunks[1];
        } else date = Utils.UNKNOWN;
        if (chunks.length > 2) { // Index 2 exists
            time = chunks[2];
        } else time = Utils.UNKNOWN;
        return (chunks.length > 0) ? chunks[0] : Utils.UNKNOWN;
    }

    private CallRecord(String name, String path, long size, String date, String time, boolean checked) {
        this.name = name;
        this.path = path;
        this.size = size;
        this.date = date;
        this.time = time;
        this.checked = checked;
    }

    public CallRecord getCopy() {
        return new CallRecord(this.name, this.path, this.size, this.date, this.time, this.checked);
    }

    public CallRecord getCopy(boolean checked) {
        return new CallRecord(this.name, this.path, this.size, this.date, this.time, checked);
    }

    public boolean isObjectSame(CallRecord that) {
        return this == that ||
                this.path.equals(that.getPath());
    }

    public boolean isContentSame(CallRecord that) {
        return this.path.equals(that.getPath())
                && this.checked == that.isChecked();
    }

    public String getName() {
        return name;
    }

    public String getPath() {
        return path;
    }

    public long getSize() {
        return size;
    }

    public String getDate() {
        return date;
    }

    public String getTime() {
        return time;
    }

    public boolean isChecked() {
        return checked;
    }

    @NonNull
    @Override
    public String toString() {
        return name + " -> " + checked;
    }

    public void setChecked(boolean checked) {
        this.checked = checked;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;

        CallRecord that = (CallRecord) o;

        return path.equals(that.path);
    }

    @Override
    public int hashCode() {
        return path.hashCode();
    }
}
