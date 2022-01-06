package com.puteffort.callrecords.adapter;

import android.content.Context;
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
import com.puteffort.callrecords.utils.Utils;

import java.util.ArrayList;
import java.util.List;

public class CallRecordAdapter extends RecyclerView.Adapter<CallRecordAdapter.CallRecordHolder> {
    private final List<CallRecord> callRecords;
    private final Context context;
    private final CallRecordAction callRecordAction;

    public interface CallRecordAction {
        boolean clickCard(CallRecord callRecord, boolean isChecked);
        void longSelectCard(String path, boolean add);
    }

    public CallRecordAdapter(Context context, CallRecordAction callRecordAction) {
        this.context = context;
        this.callRecordAction = callRecordAction;
        this.callRecords = new ArrayList<>();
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
        CallRecord callRecord = callRecords.get(position);
        holder.name.setText(callRecord.getName());
        holder.date.setText(Utils.getFormattedDate(callRecord.getDate()));
        holder.duration.setText(Utils.getFormattedDuration(callRecord.getDuration()));
        holder.cardView.setChecked(callRecord.isChecked());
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
            return oldList.get(oldItemPosition).getPath()
                    .equals(newList.get(newItemPosition).getPath());
        }

        @Override
        public boolean areContentsTheSame(int oldItemPosition, int newItemPosition) {
            return oldList.get(oldItemPosition).equals(newList.get(newItemPosition));
        }
    }

    class CallRecordHolder extends RecyclerView.ViewHolder {
        TextView name, date, duration;
        MaterialCardView cardView;

        public CallRecordHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.name_text_view);
            date = itemView.findViewById(R.id.call_date_text_view);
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
                if (callRecordAction.clickCard(callRecords.get(getAdapterPosition()), cardView.isChecked())) {
                    // Long press already activated
                    cardView.setChecked(!cardView.isChecked());
                    callRecord.setChecked(cardView.isChecked());
                }
            });
        }
    }
}
