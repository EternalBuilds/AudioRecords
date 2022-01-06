package com.puteffort.callrecords.viewmodel;

import static com.puteffort.callrecords.utils.Utils.getDuration;

import android.app.Application;
import android.os.AsyncTask;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.puteffort.callrecords.model.CallRecord;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivityViewModel extends AndroidViewModel {
    private List<CallRecord> originalRecords, queriedRecords;
    private final MutableLiveData<List<CallRecord>> queriedRecordsLiveData;
    private final Handler handler;

    private final Set<String> selectedCallRecords;
    private final MutableLiveData<Integer> selectedCallRecordsCount;

    private static final String[] CALL_FOLDER = {"Call"};
    private static final String ACCESS_STORAGE_TAG = "Access Storage";
    private static final String FILE_NAME = "File Name";

    public MainActivityViewModel(@NonNull Application application) {
        super(application);
        queriedRecordsLiveData = new MutableLiveData<>();
        selectedCallRecords = new HashSet<>();
        selectedCallRecordsCount = new MutableLiveData<>();

        handler = new Handler(Looper.getMainLooper());
        fetchCallRecords();
    }

    private void fetchCallRecords() {
        AsyncTask.execute(() -> {
            try {
                List<CallRecord> newOriginalRecords = new ArrayList<>();
                List<CallRecord> newQueriedRecords = new ArrayList<>();

                File storage = Environment.getExternalStorageDirectory();
                Log.d(FILE_NAME, "Storage = " + storage.getAbsolutePath());

                for (String folderName: CALL_FOLDER) {
                    File folder = new File(storage.getAbsolutePath() + "/" + folderName);
                    if (folder.exists()) {
                        Log.d(FILE_NAME, "Folder " + folder.getAbsolutePath() + " exists.");
                        File[] files = folder.listFiles();
                        Log.d(FILE_NAME, (files == null) ? "Files NULL" : "Files = " + files.length);
                        if (files == null) continue;
                        int i = 0;
                        for (File file: files) {
                            if (file.isFile()) {
                                Log.d(FILE_NAME, ++i + " " + file.getName());
                                String fileName = file.getName().substring("Call recording ".length());
                                String[] chunks = fileName.split("_");
                                if (chunks.length < 2) continue;
                                try {
                                    CallRecord callRecord = new CallRecord(chunks[0], chunks[1],
                                            getDuration(file), file.getAbsolutePath());
                                    newOriginalRecords.add(callRecord);
                                    newQueriedRecords.add(callRecord.getCopy());
                                } catch (Exception ignore) {}
                                if (i == 10) break; // TODO()
                            }
                        }
                    }
                }

                originalRecords = newOriginalRecords;
                queriedRecords = newQueriedRecords;
                handler.post(() -> queriedRecordsLiveData.setValue(queriedRecords));
            } catch (Exception exception) {
                Log.e(ACCESS_STORAGE_TAG, "Something went wrong while accessing records: "
                        + exception.getMessage() + "\n" + Arrays.toString(exception.getStackTrace()));
            }
        });
    }

    public synchronized void onQueryTextChange(String newText) {
        AsyncTask.execute(() -> {
            List<CallRecord> newRecords = new ArrayList<>();
            for (CallRecord callRecord: originalRecords) {
                if (callRecord.getName().toLowerCase().contains(newText))
                    newRecords.add(callRecord.getCopy());
            }
            queriedRecords = newRecords;
            handler.post(() -> queriedRecordsLiveData.setValue(queriedRecords));
        });
    }

    public void longSelectCard(String path, boolean add) {
        if (add) selectedCallRecords.add(path);
        else selectedCallRecords.remove(path);
        selectedCallRecordsCount.setValue(selectedCallRecords.size());
    }

    public synchronized void selectAll() {
        AsyncTask.execute(() -> {
            List<CallRecord> newRecords = new ArrayList<>();
            for (CallRecord callRecord: queriedRecords) {
                if (callRecord.isChecked())
                    newRecords.add(callRecord);
                else {
                    CallRecord newCallRecord = callRecord.getCopy();
                    newCallRecord.setChecked(true);
                    newRecords.add(newCallRecord);
                }
                selectedCallRecords.add(callRecord.getPath());
            }
            queriedRecords = newRecords;
            handler.post(() -> {
                queriedRecordsLiveData.setValue(queriedRecords);
                selectedCallRecordsCount.setValue(selectedCallRecords.size());
            });
        });
    }

    public synchronized void deselectAll() {
        AsyncTask.execute(() -> {
            List<CallRecord> newRecords = new ArrayList<>();
            for (CallRecord callRecord: queriedRecords) {
                if (!callRecord.isChecked())
                    newRecords.add(callRecord);
                else {
                    CallRecord newCallRecord = callRecord.getCopy();
                    newCallRecord.setChecked(false);
                    newRecords.add(newCallRecord);
                }
            }
            queriedRecords = newRecords;
            selectedCallRecords.clear();
            handler.post(() -> {
                queriedRecordsLiveData.setValue(queriedRecords);
                selectedCallRecordsCount.setValue(selectedCallRecords.size());
            });
        });
    }

    public boolean isSelected(String path) {
        return selectedCallRecords.contains(path);
    }

    public Set<String> getSelectedCallRecords() {
        return selectedCallRecords;
    }

    public LiveData<Integer> getSelectedCallRecordsCount() {
        return selectedCallRecordsCount;
    }

    public int getQueriedRecordsCount() {
        return queriedRecords.size();
    }

    public LiveData<List<CallRecord>> getQueriedRecordsLiveData() {
        return queriedRecordsLiveData;
    }
}
