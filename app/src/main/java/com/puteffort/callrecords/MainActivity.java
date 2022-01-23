package com.puteffort.callrecords;

import static android.Manifest.permission.READ_EXTERNAL_STORAGE;
import static android.Manifest.permission.WRITE_EXTERNAL_STORAGE;
import static android.view.View.GONE;
import static android.view.View.VISIBLE;
import static com.puteffort.callrecords.viewmodel.MainActivityViewModel.DATE_TIME_SORT;
import static com.puteffort.callrecords.viewmodel.MainActivityViewModel.NAME_SORT;
import static com.puteffort.callrecords.viewmodel.MainActivityViewModel.SIZE_SORT;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.PendingIntent;
import android.app.RecoverableSecurityException;
import android.content.ContentUris;
import android.content.Intent;
import android.content.IntentSender;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.AsyncTask;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.format.Formatter;
import android.view.MenuItem;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.IntentSenderRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.PopupMenu;
import androidx.appcompat.widget.SearchView;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.databinding.DataBindingUtil;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.GridLayoutManager;

import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.puteffort.callrecords.adapter.CallRecordAdapter;
import com.puteffort.callrecords.databinding.ActivityMainBinding;
import com.puteffort.callrecords.model.CallRecord;
import com.puteffort.callrecords.utils.Utils;
import com.puteffort.callrecords.viewmodel.MainActivityViewModel;

import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends AppCompatActivity implements SearchView.OnQueryTextListener, CallRecordAdapter.CallRecordAction, PopupMenu.OnMenuItemClickListener {
    private MainActivityViewModel viewModel;
    private ActivityMainBinding binding;
    private CallRecordAdapter callRecordAdapter;
    private Handler handler;
    private ActivityResultLauncher<IntentSenderRequest> androidRLauncher, androidQLauncher;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = DataBindingUtil.setContentView(this, R.layout.activity_main);

        if (permissionsGranted()) {
            setComponents();
            setListeners();
            setObservers();
        } else {
            launchLogoActivity();
        }
    }

    private void setComponents() {
        viewModel = new ViewModelProvider(this).get(MainActivityViewModel.class);
        handler = new Handler(Looper.getMainLooper());

        androidRLauncher = registerForActivityResult(new ActivityResultContracts.StartIntentSenderForResult(), result -> {
            if (result.getResultCode() == Activity.RESULT_OK) {
                Set<String> paths = Utils.getCallRecordPaths(viewModel.getSelectedCallRecords());
                postDeleteAction(paths, viewModel.getSelectedCallRecordsSize());
            }
        });

        androidQLauncher = registerForActivityResult(new ActivityResultContracts.StartIntentSenderForResult(), result -> {
            // Need to explicitly delete file again if result.getCode() == Activity.RESULT_OK
        });

        binding.recyclerView.setLayoutManager(new GridLayoutManager(this,
                Utils.calculateNoOfColumns(this, 420)));
        binding.recyclerView.setHasFixedSize(true);
        callRecordAdapter = new CallRecordAdapter(this, this, viewModel);
        binding.recyclerView.setAdapter(callRecordAdapter);
    }

    private void setListeners() {
        binding.searchView.setOnQueryTextListener(this);
        binding.selectAllCheckBox.setOnClickListener(view ->
                viewModel.wholeSelection(binding.selectAllCheckBox.isChecked()));

        binding.filterButton.setOnClickListener(view -> {
            PopupMenu popup = new PopupMenu(this, view);
            popup.setOnMenuItemClickListener(this);
            popup.inflate(R.menu.filter_menu);
            popup.show();
        });

        binding.scrollToTopButton.setOnClickListener(v -> binding.recyclerView.scrollToPosition(0));
        binding.scrollToBottomButton.setOnClickListener(v ->
                binding.recyclerView.scrollToPosition(callRecordAdapter.getItemCount()-1));

        binding.orderButton.setOnClickListener(view -> viewModel.changeOrder());

        binding.shareButton.setOnClickListener(view -> {
            if (view.getVisibility() != VISIBLE) return;
            Set<CallRecord> selectedRecords = viewModel.getSelectedCallRecords();
            if (selectedRecords.isEmpty()) {
                makeToast("Nothing to share !");
                return;
            }
            binding.progressBar.setVisibility(View.VISIBLE);
            AsyncTask.execute(() -> {
                Intent intent = new Intent(Intent.ACTION_SEND_MULTIPLE);
                ArrayList<Uri> files = new ArrayList<>();
                for(CallRecord callRecord: selectedRecords) {
                    File file = new File(callRecord.getPath());
                    Uri fileUri = FileProvider.getUriForFile(this,
                            getApplicationContext().getPackageName() + ".provider", file);
                    files.add(fileUri);
                }
                intent.putExtra(Intent.EXTRA_SUBJECT, "Recordings to share ..");
                intent.setType("audio/*");
                intent.putParcelableArrayListExtra(Intent.EXTRA_STREAM, files);
                intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                handler.post(() -> {
                    startActivity(Intent.createChooser(intent, "Choose application to share"));
                    binding.progressBar.setVisibility(View.INVISIBLE);
                });
            });
        });

        binding.deleteButton.setOnClickListener(view -> {
            if (view.getVisibility() != VISIBLE) return;
            Set<CallRecord> selectedRecords = viewModel.getSelectedCallRecords();
            if (selectedRecords.isEmpty()) {
                makeToast("Nothing to delete !");
                return;
            }

            String message = "Are you sure you want to delete "
                    + selectedRecords.size() + " recording" +
                    ((selectedRecords.size() > 1) ? "s" : "") + " ?";
            new AlertDialog.Builder(this).setIcon(R.drawable.ic_trash_icon)
                    .setTitle("Permanently Delete").setMessage(message)
                    .setPositiveButton("Yes", (dialog, which) ->
                            deleteRecordings(new ArrayList<>(selectedRecords)))
                    .setNegativeButton("No", null).show();
        });
    }

    private void setObservers() {
        viewModel.getQueriedRecordsLiveData().observe(this, queriedRecords -> {
            if (queriedRecords == null) return;
            callRecordAdapter.setCallRecords(queriedRecords);
            if (queriedRecords.isEmpty()) {
                binding.emptyRecyclerViewMessage.setText(getString(R.string.no_recordings_found));
                binding.emptyRecyclerViewMessage.setVisibility(VISIBLE);
            } else {
                binding.emptyRecyclerViewMessage.setVisibility(View.INVISIBLE);
            }
        });

        viewModel.isAscendingOrder().observe(this, isAscending -> {
            if (isAscending) {
                binding.orderButton.setText("A-Z");
                binding.orderButton.setIconResource(R.drawable.ic_baseline_keyboard_arrow_up_24);
            } else {
                binding.orderButton.setText("Z-A");
                binding.orderButton.setIconResource(R.drawable.ic_baseline_keyboard_arrow_down_24);
            }
        });

        viewModel.getCurrentSort().observe(this, currentSort -> {
            Integer id;
            switch (currentSort) {
                case NAME_SORT: id = R.string.name; break;
                case DATE_TIME_SORT: id = R.string.date_time; break;
                case SIZE_SORT: id = R.string.size; break;
                default: id = null;
            }
            if (id != null) binding.filterButton.setText(getString(id));
        });

        viewModel.getSelectedCallRecordsCount().observe(this, count -> {
            if (count == null || count == 0) {
                binding.selectCount.setVisibility(GONE);
                binding.selectAllCheckBox.setVisibility(GONE);
                binding.shareButton.setVisibility(GONE);
                binding.deleteButton.setVisibility(GONE);

                binding.searchView.setVisibility(View.VISIBLE);
                binding.filterButton.setVisibility(VISIBLE);
                binding.orderButton.setVisibility(VISIBLE);
            } else {
                binding.selectCount.setVisibility(View.VISIBLE);
                String countAndSize = count + "  (" +
                        Formatter.formatFileSize(this, viewModel.getSelectedCallRecordsSize())
                        + ")";
                binding.selectCount.setText(countAndSize);

                binding.selectAllCheckBox.setVisibility(View.VISIBLE);
                binding.selectAllCheckBox.setChecked(count == viewModel.getQueriedRecordsCount());

                binding.shareButton.setVisibility(View.VISIBLE);
                binding.deleteButton.setVisibility(View.VISIBLE);

                binding.searchView.setVisibility(View.INVISIBLE);
                binding.filterButton.setVisibility(GONE);
                binding.orderButton.setVisibility(GONE);
            }
        });

        viewModel.isDataLoading().observe(this, isDataLoading ->
                binding.progressBar.setVisibility(isDataLoading ? View.VISIBLE : View.INVISIBLE));
    }

    private void deleteRecordings(List<CallRecord> callRecords) {
        AlertDialog alertDialog;
        LinearProgressIndicator progressBar;
        TextView deleteNumber, deletePercentage;

        @SuppressLint("InflateParams") View view = getLayoutInflater().inflate(R.layout.delete_progress, null);
        alertDialog = new AlertDialog.Builder(this)
                .setCancelable(false)
                .setView(view)
                .create();
        progressBar = view.findViewById(R.id.deleteProgressBar);
        deleteNumber = view.findViewById(R.id.deleteNumbers);
        deletePercentage = view.findViewById(R.id.deletePercentage);

        String initialProgress = "0 / " + callRecords.size();
        deleteNumber.setText(initialProgress);
        deletePercentage.setText("0 %");

        binding.progressBar.setVisibility(VISIBLE);
        AsyncTask.execute(() -> {
            ArrayList<Uri> uris = getUris(callRecords);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                PendingIntent pendingIntent = MediaStore.createDeleteRequest(getContentResolver(), uris);
                androidRLauncher.launch(new IntentSenderRequest.Builder(pendingIntent).build());
            } else {
                handler.post(alertDialog::show);
                Set<String> deletedFiles = new HashSet<>();
                long deleteSize = 0;

                for (int i = 0; i < callRecords.size(); i++) {
                    try {
                        int filesDeleted = getContentResolver().delete(uris.get(i), null, null);
                        if (filesDeleted == 1) {
                            deletedFiles.add(callRecords.get(i).getPath());
                            deleteSize += callRecords.get(i).getSize();
                            updateDeleteProgress(deletedFiles.size(), callRecords.size(), progressBar, deletePercentage, deleteNumber);
                        }
                    } catch (SecurityException exp) {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            RecoverableSecurityException recoverableException = (RecoverableSecurityException) exp;
                            IntentSender intentSender = recoverableException.getUserAction().getActionIntent().getIntentSender();
                            androidQLauncher.launch(new IntentSenderRequest.Builder(intentSender).build());
                        }
                    }
                }
                long finalDeleteSize = deleteSize;
                handler.post(() -> {
                    alertDialog.dismiss();
                    postDeleteAction(deletedFiles, finalDeleteSize);
                });
            }
        });
    }

    private void updateDeleteProgress(int count, int total, LinearProgressIndicator progressBar,
                                      TextView deletePercentage, TextView deleteNumber) {
        String progress = count + " / " + total;
        int percentage = (count * 100) / total;
        handler.post(() -> {
            progressBar.setProgressCompat(percentage, false);
            String percentageString = percentage + " %";
            deletePercentage.setText(percentageString);
            deleteNumber.setText(progress);
        });
    }

    private void postDeleteAction(Set<String> deletedFiles, long deleteSize) {
        makeToast(deletedFiles.size() + " file" +
                (deletedFiles.size() > 1 ? "s" : "") + " deleted !");
        if (!deletedFiles.isEmpty())
            viewModel.deleteFiles(deletedFiles, deleteSize);
        else
            handler.post(() -> binding.progressBar.setVisibility(View.INVISIBLE));
    }

    private ArrayList<Uri> getUris(List<CallRecord> callRecords) {
        String[] projection = { MediaStore.Audio.Media._ID };
        String selection = MediaStore.Audio.Media.DATA + " =?";

        ArrayList<Uri> uris = new ArrayList<>();
        Uri queryUri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;
        for (CallRecord callRecord: callRecords) {
            Cursor cursor = getContentResolver().query(queryUri, projection,
                    selection, new String[]{callRecord.getPath()}, null);

            if (cursor != null) {
                if (cursor.moveToNext()) {
                    long id = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID));
                    uris.add(ContentUris.withAppendedId(queryUri, id));
                }
                cursor.close();
            }
        }
        return uris;
    }

    @Override
    public boolean clickCard(CallRecord callRecord, boolean isChecked) {
        if (viewModel.getSelectedCallRecords().size() > 0) {
            longSelectCard(callRecord, !isChecked);
            return true;
        }
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW);
            File file = new File(callRecord.getPath());
            Uri fileUri = FileProvider.getUriForFile(this, getApplicationContext().getPackageName() + ".provider", file);
            intent.setDataAndType(fileUri, "audio/*");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(intent);
        } catch (Exception exception) {
            makeToast("Unable to play this file :(");
        }
        return false;
    }

    @Override
    public void longSelectCard(CallRecord callRecord, boolean add) {
        viewModel.selectCard(callRecord, add);
    }

    @Override
    public void scrollToStart() {
        binding.recyclerView.scrollToPosition(0);
    }

    @Override
    public void onBackPressed() {
        if (viewModel.getSelectedCallRecords().size() > 0)
            viewModel.wholeSelection(false);
        else
            super.onBackPressed();
    }

    @SuppressLint("NonConstantResourceId")
    @Override
    public boolean onMenuItemClick(MenuItem item) {
        Integer sort;
        switch (item.getItemId()) {
            case R.id.name_filter: {
                sort = NAME_SORT;
                break;
            }
            case R.id.date_time_filter: {
                sort = DATE_TIME_SORT;
                break;
            }
            case R.id.size_filter: {
                sort = SIZE_SORT;
                break;
            }
            default: sort = null;
        }
        if (sort != null) {
            viewModel.sort(sort);
            return true;
        }
        return false;
    }

    private void makeToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    @Override
    public boolean onQueryTextSubmit(String query) {
        return false;
    }

    @Override
    public boolean onQueryTextChange(String newText) {
        viewModel.onQueryTextChange(newText.trim().toLowerCase());
        return true;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!permissionsGranted()) {
            launchLogoActivity();
        }
    }

    private boolean permissionsGranted() {
        return ContextCompat.checkSelfPermission(this, READ_EXTERNAL_STORAGE)
                + ContextCompat.checkSelfPermission(this, WRITE_EXTERNAL_STORAGE)
                == PackageManager.PERMISSION_GRANTED;
    }

    private void launchLogoActivity() {
        startActivity(new Intent(this, LogoActivity.class));
        finish();
    }
}