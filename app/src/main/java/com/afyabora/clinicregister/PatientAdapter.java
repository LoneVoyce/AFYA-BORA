package com.afyabora.clinicregister;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class PatientAdapter extends RecyclerView.Adapter<PatientAdapter.VH> {

    public interface OnPatientClick { void onClick(Patient p); }

    private final List<Patient> items = new ArrayList<>();
    private final OnPatientClick listener;

    public PatientAdapter(OnPatientClick listener) { this.listener = listener; }

    public void setItems(List<Patient> list) {
        items.clear(); items.addAll(list); notifyDataSetChanged();
    }

    @NonNull @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_patient, parent, false);
        return new VH(v);
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int position) {
        Patient p = items.get(position);
        h.name.setText(p.getPatientId() + "  •  " + p.getFullName());
        h.meta.setText(p.getGender() + ", " + p.getAge() + " yrs  •  " + p.getWard());
        h.phone.setText(p.getPhone());
        h.admitted.setText(p.isAdmitted() ? "Admitted" : "Not admitted");
        h.itemView.setOnClickListener(v -> listener.onClick(p));
    }

    @Override public int getItemCount() { return items.size(); }

    static class VH extends RecyclerView.ViewHolder {
        TextView name, meta, phone, admitted;
        VH(View v) {
            super(v);
            name = v.findViewById(R.id.tvName); meta = v.findViewById(R.id.tvMeta);
            phone = v.findViewById(R.id.tvPhone); admitted = v.findViewById(R.id.tvAdmitted);
        }
    }
}

