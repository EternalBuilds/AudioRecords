package com.puteffort.callrecords;

import static android.Manifest.permission.WRITE_EXTERNAL_STORAGE;
import static android.Manifest.permission.READ_EXTERNAL_STORAGE;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Toast;

import java.util.Arrays;

public class LogoActivity extends AppCompatActivity {
    private final int PERMISSION_CODE = 12;
    private final String[] permissions = new String[]{READ_EXTERNAL_STORAGE, WRITE_EXTERNAL_STORAGE};

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_logo);
    }

    private void checkForPermissions() {
        if (ContextCompat.checkSelfPermission(this, READ_EXTERNAL_STORAGE)
                + ContextCompat.checkSelfPermission(this, WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            askForPermissions();
        } else {
            launchMainActivity();
        }
    }

    private void askForPermissions() {
        ActivityCompat.requestPermissions(this, permissions, PERMISSION_CODE);
    }

    private void launchMainActivity() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    private boolean stringArraysEqual(String[] first, String[] second) {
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
        if (requestCode == PERMISSION_CODE && stringArraysEqual(permissions, this.permissions)) {
            if (Arrays.stream(grantResults).allMatch(permission ->
                    permission == PackageManager.PERMISSION_GRANTED)) {
                launchMainActivity();
            } else {
                makeToast("Please grant STORAGE permission to make this app work !");
                if (ActivityCompat.shouldShowRequestPermissionRationale(this, READ_EXTERNAL_STORAGE) ||
                        ActivityCompat.shouldShowRequestPermissionRationale(this, WRITE_EXTERNAL_STORAGE)) {
                    // If user has not chosen "Don't ask again", ask again
                    askForPermissions();
                } else {
                    // If user has chosen "Don't ask again", show the settings page of the app
                    try {
                        Intent intent = new Intent();
                        intent.setAction(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                        Uri uri = Uri.fromParts("package", getPackageName(), null);
                        intent.setData(uri);
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                        startActivity(intent);
                    } catch (Exception e) {
                        makeToast("Please go to Settings and grant STORAGE permission to make this app work !");
                    }
                }
            }
        }
    }

    private void makeToast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        checkForPermissions();
    }
}