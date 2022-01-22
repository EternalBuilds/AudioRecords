package com.puteffort.callrecords.viewmodel;

import static com.puteffort.callrecords.utils.Utils.getFormattedDuration;

import android.app.Application;
import android.os.AsyncTask;
import android.os.Handler;
import android.os.Looper;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import com.puteffort.callrecords.adapter.CallRecordAdapter;
import com.puteffort.callrecords.model.CallRecord;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class MainActivityViewModel extends AndroidViewModel implements CallRecordAdapter.ViewModelInterface {
    private List<CallRecord> originalRecords, queriedRecords;
    private final MutableLiveData<List<CallRecord>> queriedRecordsLiveData;
    private final Handler handler;

    private final Set<CallRecord> selectedCallRecords;
    private final MutableLiveData<Integer> selectedCallRecordsCount;
    private long selectedCallRecordsSize = 0;

    private final Map<String, String> durationMap;

    private final MutableLiveData<Boolean> isDataLoading;

    private final String[] CALL_FOLDERS = {"Call", "Recordings/Call"};
    private final int LENGTH_TO_CHOP = "Call Recording ".length();

    public static final int NAME_SORT = 1;
    public static final int DATE_TIME_SORT = 2;
    public static final int SIZE_SORT = 3;

    private final MutableLiveData<Integer> currentSort;
    private final MutableLiveData<Boolean> isAscendingLiveData;
    private boolean isAscending;

    private String previousSearch = "";

    public MainActivityViewModel(@NonNull Application application) {
        super(application);
        queriedRecordsLiveData = new MutableLiveData<>();
        selectedCallRecords = new HashSet<>();
        selectedCallRecordsCount = new MutableLiveData<>(0);

        isDataLoading = new MutableLiveData<>(true);
        durationMap = new HashMap<>();

        currentSort = new MutableLiveData<>(DATE_TIME_SORT);
        isAscending = false;
        isAscendingLiveData = new MutableLiveData<>(false);

        handler = new Handler(Looper.getMainLooper());
        fetchCallRecords();
    }

    public void fetchCallRecords() {
        AsyncTask.execute(() -> {
            try {
                handler.post(() -> isDataLoading.setValue(true));
                List<CallRecord> newOriginalRecords = new ArrayList<>();
                List<CallRecord> newQueriedRecords = new ArrayList<>();

                File[] storages = ContextCompat.getExternalFilesDirs(getApplication(),null);
                for (int i = 0; i < storages.length; i++) {
                    File file = storages[i];
                    int count = 0;
                    while (file != null && count < 4) {
                        file = file.getParentFile();
                        count++;
                    }
                    storages[i] = file;
                }

                List<File> files = new ArrayList<>();
                for (File storage: storages) {
                    if (storage == null) continue;
                    for (String folderName : CALL_FOLDERS) {
                        File folder = new File(storage.getAbsolutePath() + "/" + folderName);
                        if (folder.exists()) {
                            File[] tmpFiles = folder.listFiles();
                            if (tmpFiles == null) continue;
                            files.addAll(Arrays.asList(tmpFiles));
                        }
                    }
                }
                for (File file: files) {
                    if (file.isFile()) {
                        CallRecord callRecord = new CallRecord(file.getName().substring(LENGTH_TO_CHOP),
                                file.getAbsolutePath(), file.length());
                        newOriginalRecords.add(callRecord);
                        newQueriedRecords.add(callRecord.getCopy());
                    }
                }

                originalRecords = newOriginalRecords;
                queriedRecords = newQueriedRecords;
                handler.post(this::fetchFormattedDuration);
                sort(currentSort.getValue() == null ? DATE_TIME_SORT : currentSort.getValue());
            } catch (Exception exception) {
                handler.post(() -> isDataLoading.setValue(false));
            }
        });
    }

    private void fetchFormattedDuration() {
        AsyncTask.THREAD_POOL_EXECUTOR.execute(() -> {
            for (CallRecord callRecord: originalRecords) {
                durationMap.put(callRecord.getPath(), getFormattedDuration(callRecord.getPath()));
            }
        });
    }

    public synchronized void sort(int sort) {
        handler.post(() -> isDataLoading.setValue(true));
        AsyncTask.execute(() -> {
            queriedRecords.sort((r1, r2) -> {
                switch (sort) {
                    case NAME_SORT:
                        return r1.getName().compareToIgnoreCase(r2.getName());
                    case DATE_TIME_SORT: {
                        if (r1.getDate().equals(r2.getDate()))
                            return r1.getTime().compareTo(r2.getTime());
                        return r1.getDate().compareTo(r2.getDate());
                    }
                    case SIZE_SORT:
                        return (int) (r1.getSize() - r2.getSize());
                    default:
                        return 0;
                }
            });

            if (!isAscending) // need to reverse
                Collections.reverse(queriedRecords);
            handler.post(() -> {
                isDataLoading.setValue(false);
                queriedRecordsLiveData.setValue(queriedRecords);
                currentSort.setValue(sort);
            });
        });
    }

    public synchronized void changeOrder() {
        AsyncTask.execute(() -> {
            handler.post(() -> isDataLoading.setValue(true));
            Collections.reverse(queriedRecords);
            handler.post(() -> {
                isDataLoading.setValue(false);
                queriedRecordsLiveData.setValue(queriedRecords);
                isAscending = !isAscending;
                isAscendingLiveData.setValue(isAscending);
            });
        });
    }

    public synchronized void deleteFiles(Set<String> deletedFiles, long deleteSize) {
        isDataLoading.setValue(true);
        AsyncTask.execute(() -> {
            List<CallRecord> newCallRecords = new ArrayList<>();
            List<CallRecord> newOriginalCallRecords = new ArrayList<>();
            for (CallRecord callRecord: queriedRecords) {
                if (!deletedFiles.contains(callRecord.getPath()))
                    newCallRecords.add(callRecord);
            }
            for (CallRecord callRecord: originalRecords) {
                if (!deletedFiles.contains(callRecord.getPath()))
                    newOriginalCallRecords.add(callRecord);
            }
            selectedCallRecords.clear();
            selectedCallRecordsSize -= deleteSize;
            originalRecords = newOriginalCallRecords;
            queriedRecords = newCallRecords;
            handler.post(() -> {
                isDataLoading.setValue(false);
                queriedRecordsLiveData.setValue(queriedRecords);
                selectedCallRecordsCount.setValue(selectedCallRecords.size());
            });
        });
    }

    public synchronized void onQueryTextChange(String newText) {
        if (newText.equals(previousSearch)) return;
        isDataLoading.setValue(true);
        previousSearch = newText;
        AsyncTask.execute(() -> {
            List<CallRecord> newRecords = new ArrayList<>();
            for (CallRecord callRecord: originalRecords) {
                if (callRecord.getName().toLowerCase().contains(newText))
                    newRecords.add(callRecord.getCopy());
            }
            queriedRecords = newRecords;
            sort(currentSort.getValue() == null ? DATE_TIME_SORT : currentSort.getValue());
        });
    }

    public void selectCard(CallRecord callRecord, boolean add) {
        if (add) {
            selectedCallRecords.add(callRecord);
            selectedCallRecordsSize += callRecord.getSize();
        } else {
            selectedCallRecords.remove(callRecord);
            selectedCallRecordsSize -= callRecord.getSize();
        }
        selectedCallRecordsCount.setValue(selectedCallRecords.size());
    }

    @Override
    public String getFileDuration(String path) {
        if (!durationMap.containsKey(path)) {
            durationMap.put(path, getFormattedDuration(path));
        }
        return durationMap.get(path);
    }

    @Override
    public boolean isChecked(CallRecord callRecord) {
        return selectedCallRecords.contains(callRecord);
    }

    public synchronized void wholeSelection(boolean selectAll) {
        AsyncTask.execute(() -> {
            List<CallRecord> newRecords = new ArrayList<>();
            selectedCallRecordsSize = 0;
            for (CallRecord callRecord: queriedRecords) {
                newRecords.add(callRecord.getCopy(selectAll));
                if (selectAll) {
                    selectedCallRecords.add(callRecord);
                    selectedCallRecordsSize += callRecord.getSize();
                }
            }
            queriedRecords = newRecords;
            if (!selectAll)
                selectedCallRecords.clear();
            handler.post(() -> {
                queriedRecordsLiveData.setValue(queriedRecords);
                selectedCallRecordsCount.setValue(selectedCallRecords.size());
            });
        });
    }

    public LiveData<Integer> getCurrentSort() {
        return currentSort;
    }

    public LiveData<Boolean> isAscendingOrder() {
        return isAscendingLiveData;
    }

    public Set<CallRecord> getSelectedCallRecords() {
        return selectedCallRecords;
    }

    public LiveData<Integer> getSelectedCallRecordsCount() {
        return selectedCallRecordsCount;
    }

    public long getSelectedCallRecordsSize() {
        return selectedCallRecordsSize;
    }

    public int getQueriedRecordsCount() {
        return queriedRecords.size();
    }

    public LiveData<List<CallRecord>> getQueriedRecordsLiveData() {
        return queriedRecordsLiveData;
    }

    public LiveData<Boolean> isDataLoading() {
        return isDataLoading;
    }
}
