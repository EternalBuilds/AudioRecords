package com.puteffort.callrecords.adapter;

import android.content.Context;
import android.os.AsyncTask;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.card.MaterialCardView;
import com.puteffort.callrecords.R;
import com.puteffort.callrecords.model.CallRecord;

import java.util.ArrayList;
import java.util.List;

public class CallRecordAdapter extends RecyclerView.Adapter<CallRecordAdapter.CallRecordHolder> {
    private final List<CallRecord> callRecords;
    private final Context context;
    private final CallRecordAction callRecordAction;
    private final ViewModelInterface viewModel;
    private final Handler handler;

    public interface CallRecordAction {
        boolean clickCard(CallRecord callRecord, boolean isChecked);
        void longSelectCard(String path, boolean add);
    }

    public interface ViewModelInterface {
        String getFileDuration(String path);
        String getFileDate(String path);
        String getFileTime(String path);
        boolean isChecked(String path);
    }

    public CallRecordAdapter(Context context, CallRecordAction callRecordAction, ViewModelInterface viewModel) {
        this.context = context;
        this.callRecordAction = callRecordAction;
        this.viewModel = viewModel;
        this.callRecords = new ArrayList<>();
        handler = new Handler(Looper.getMainLooper());
    }

    public synchronized void setCallRecords(List<CallRecord> callRecords) {
        DiffUtil.DiffResult diffResult = DiffUtil.calculateDiff(new CallRecordCallback(this.callRecords, callRecords));
        this.callRecords.clear();
        this.callRecords.addAll(callRecords);
        diffResult.dispatchUpdatesTo(this);
    }

    @NonNull
    @Override
    public CallRecordHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.call_recording_card, parent, false);
        return new CallRecordHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull CallRecordHolder holder, int position) {
        AsyncTask.execute(() -> {
            CallRecord callRecord = callRecords.get(position);
            String duration = viewModel.getFileDuration(callRecord.getPath());
            String dateTime = viewModel.getFileDate(callRecord.getDate()) + "    "
                    + viewModel.getFileTime(callRecord.getTime());
            handler.post(() -> {
                holder.duration.setText(duration);
                holder.name.setText(callRecord.getName());
                holder.dateTime.setText(dateTime);
                holder.cardView.setChecked(viewModel.isChecked(callRecord.getPath()));
            });
        });
    }

    @Override
    public int getItemCount() {
        return callRecords.size();
    }

    private static class CallRecordCallback extends DiffUtil.Callback {
        private final List<CallRecord> newList, oldList;

        public CallRecordCallback(List<CallRecord> oldList,
                                   List<CallRecord> newList) {
            this.oldList = oldList;
            this.newList = newList;
        }

        @Override
        public int getOldListSize() {
            return oldList.size();
        }

        @Override
        public int getNewListSize() {
            return newList.size();
        }

        @Override
        public boolean areItemsTheSame(int oldItemPosition, int newItemPosition) {
            return oldList.get(oldItemPosition).isObjectSame(newList.get(newItemPosition));
        }

        @Override
        public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
            return oldList.get(oldItemPosition).isContentSame(newList.get(newItemPosition));
        }
    }

    class CallRecordHolder extends RecyclerView.ViewHolder {
        TextView name, dateTime, duration;
        MaterialCardView cardView;

        public CallRecordHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.name_text_view);
            dateTime = itemView.findViewById(R.id.call_date_time_text_view);
            duration = itemView.findViewById(R.id.call_duration_text_view);
            cardView = (MaterialCardView) itemView;

            itemView.setOnLongClickListener(view -> {
                cardView.setChecked(!cardView.isChecked());
                CallRecord callRecord = callRecords.get(getAdapterPosition());
                callRecord.setChecked(cardView.isChecked());
                callRecordAction.longSelectCard(callRecord.getPath(), cardView.isChecked());
                return true;
            });

            itemView.setOnClickListener(view -> {
                CallRecord callRecord = callRecords.get(getAdapterPosition());
                if (callRecordAction.clickCard(callRecord, cardView.isChecked())) {
                    // Long press already activated
                    cardView.setChecked(!cardView.isChecked());
                    callRecord.setChecked(cardView.isChecked());
                }
            });
        }
    }
}
