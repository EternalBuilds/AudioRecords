package com.puteffort.callrecords;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.CheckBox;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.puteffort.callrecords.adapter.CallRecordAdapter;
import com.puteffort.callrecords.model.CallRecord;
import com.puteffort.callrecords.viewmodel.MainActivityViewModel;

public class MainActivity extends AppCompatActivity implements SearchView.OnQueryTextListener, CallRecordAdapter.CallRecordAction {
    private MainActivityViewModel viewModel;
    private SearchView searchView;
    private ProgressBar progressBar;
    private TextView selectCount;
    private CheckBox selectAllCheckBox;
    private CallRecordAdapter callRecordAdapter;

    private MediaPlayer mediaPlayer;

    private final int REQUEST_CODE = 12;
    private final String[] permissions = new String[]{Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE};

    private boolean isAppStarted = false;
    private boolean needToStartAudio = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE)
                + ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            askForPermissions();
        } else {
            startFunctionality();
        }
    }

    private void askForPermissions() {
        ActivityCompat.requestPermissions(this, permissions, REQUEST_CODE);
    }

    private boolean bothEqual(String[] first, String[] second) {
        if (first.length != second.length)
            return false;
        for (int i = 0; i < first.length; i++)
            if (!first[i].equals(second[i]))
                return false;
        return true;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        boolean arePermissionsGranted = false;
        if (requestCode == REQUEST_CODE && bothEqual(permissions, this.permissions)) {
            arePermissionsGranted = true;
            for (int result: grantResults)
                if (result != PackageManager.PERMISSION_GRANTED) {
                    arePermissionsGranted = false;
                    Toast.makeText(this,
                            "Please grant STORAGE permission to make this app work !",
                            Toast.LENGTH_LONG).show();
                    if (ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.READ_EXTERNAL_STORAGE) ||
                        ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.READ_EXTERNAL_STORAGE)) {
                        askForPermissions();
                    } else {
                        // Show Intent
                        try {
                            Intent intent = new Intent();
                            intent.setAction(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                            Uri uri = Uri.fromParts("package", getPackageName(), null);
                            intent.setData(uri);
                            intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                            startActivity(intent);
                            finish();
                        } catch (Exception e) {
                            Log.d("Opening Error", e.toString());
                        }
                    }
                }
        }
        if (arePermissionsGranted) {
            if (!isAppStarted)
                startFunctionality();
        }
    }

    private void startFunctionality() {
        isAppStarted = true;
        setComponents();
        setListeners();
        setObservers();
    }

    private void setComponents() {
        viewModel = new ViewModelProvider(this).get(MainActivityViewModel.class);
        mediaPlayer = new MediaPlayer();

        searchView = findViewById(R.id.searchView);
        selectCount = findViewById(R.id.selectCount);
        selectCount.setVisibility(View.GONE);
        selectAllCheckBox = findViewById(R.id.selectAllCheckBox);
        selectAllCheckBox.setVisibility(View.GONE);

        progressBar = findViewById(R.id.progressBar);
        progressBar.setVisibility(View.VISIBLE);

        RecyclerView recyclerView = findViewById(R.id.recyclerView);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        recyclerView.setHasFixedSize(true);
        callRecordAdapter = new CallRecordAdapter(this, this);
        recyclerView.setAdapter(callRecordAdapter);
    }

    private void setListeners() {
        searchView.setOnQueryTextListener(this);
        selectAllCheckBox.setOnClickListener(view -> {
            if (selectAllCheckBox.isChecked()) {
                viewModel.selectAll();
            } else {
                viewModel.deselectAll();
            }
        });
    }

    private void setObservers() {
        viewModel.getQueriedRecordsLiveData().observe(this, queriedRecords -> {
            if (queriedRecords == null) return;
            progressBar.setVisibility(View.INVISIBLE);
            callRecordAdapter.setCallRecords(queriedRecords);
        });

        viewModel.getSelectedCallRecordsCount().observe(this, count -> {
            if (count == 0) {
                selectCount.setVisibility(View.GONE);
                selectAllCheckBox.setVisibility(View.GONE);
                searchView.setVisibility(View.VISIBLE);
            } else {
                selectCount.setVisibility(View.VISIBLE);
                selectCount.setText(String.valueOf(count));
                selectAllCheckBox.setVisibility(View.VISIBLE);
                selectAllCheckBox.setChecked(count == viewModel.getQueriedRecordsCount());
                searchView.setVisibility(View.INVISIBLE);
            }
        });
    }

    @Override
    public boolean onQueryTextSubmit(String query) {
        return false;
    }

    @Override
    public boolean onQueryTextChange(String newText) {
        progressBar.setVisibility(View.VISIBLE);
        viewModel.onQueryTextChange(newText.trim().toLowerCase());
        return true;
    }

    @Override
    public boolean clickCard(CallRecord callRecord, boolean isChecked) {
        if (viewModel.getSelectedCallRecords().size() > 0) {
            longSelectCard(callRecord.getPath(), !isChecked);
            return true;
        }
        Toast.makeText(this, "Playing audio", Toast.LENGTH_SHORT).show();
        mediaPlayer.stop();
        try {
            mediaPlayer.setDataSource(callRecord.getPath());
            mediaPlayer.prepare();
            mediaPlayer.start();
        } catch (Exception exception) {
            Toast.makeText(this, "Unable to play at this moment!", Toast.LENGTH_LONG).show();
        }
        return false;
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (needToStartAudio)
            mediaPlayer.start();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (mediaPlayer.isPlaying()) {
            mediaPlayer.stop();
            needToStartAudio = true;
        } else {
            needToStartAudio = false;
        }
    }

    @Override
    public void longSelectCard(String path, boolean add) {
        viewModel.longSelectCard(path, add);
    }

    @Override
    public void onBackPressed() {
        if (viewModel.getSelectedCallRecords().size() > 0)
            viewModel.deselectAll();
        else
            super.onBackPressed();
    }
}