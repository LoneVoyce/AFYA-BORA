package com.afyabora.clinicregister;

import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.RadioGroup;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    private static final String COLLECTION = "patients";

    private FirebaseFirestore db;
    private LocalDb localDb;
    private PatientAdapter adapter;
    private ListenerRegistration registration;
    private String[] wards;

    private TextInputLayout tilId, tilName, tilAge, tilPhone;
    private TextInputEditText etId, etName, etAge, etPhone;
    private RadioGroup rgGender;
    private TextView tvGenderError, tvStatus, tvCount;
    private Spinner spWard, spFilterWard;
    private SwitchMaterial swAdmitted, swAdmittedOnly;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        db = FirebaseFirestore.getInstance();   // Firestore (offline cache is on by default on Android)
        localDb = new LocalDb(this);            // local SQLite copy
        wards = getResources().getStringArray(R.array.wards);

        bindViews();
        setupSpinners();

        RecyclerView rv = findViewById(R.id.rvPatients);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new PatientAdapter(this::fillForm);   // tapping a row loads it into the form
        rv.setAdapter(adapter);

        findViewById(R.id.btnAdd).setOnClickListener(v -> addPatient());
        findViewById(R.id.btnSearch).setOnClickListener(v -> searchPatient());
        findViewById(R.id.btnUpdate).setOnClickListener(v -> updatePatient());
        findViewById(R.id.btnDelete).setOnClickListener(v -> confirmDelete());
        findViewById(R.id.btnClear).setOnClickListener(v -> clearForm());
        swAdmittedOnly.setOnCheckedChangeListener((b, checked) -> startListening());

        startListening();
    }

    private void bindViews() {
        tilId = findViewById(R.id.tilId); tilName = findViewById(R.id.tilName);
        tilAge = findViewById(R.id.tilAge); tilPhone = findViewById(R.id.tilPhone);
        etId = findViewById(R.id.etId); etName = findViewById(R.id.etName);
        etAge = findViewById(R.id.etAge); etPhone = findViewById(R.id.etPhone);
        rgGender = findViewById(R.id.rgGender); tvGenderError = findViewById(R.id.tvGenderError);
        tvStatus = findViewById(R.id.tvStatus); tvCount = findViewById(R.id.tvCount);
        spWard = findViewById(R.id.spWard); spFilterWard = findViewById(R.id.spFilterWard);
        swAdmitted = findViewById(R.id.swAdmitted); swAdmittedOnly = findViewById(R.id.swAdmittedOnly);
    }

    private void setupSpinners() {
        ArrayAdapter<String> wardAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, wards);
        wardAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spWard.setAdapter(wardAdapter);

        // EXTENSION: ward filter = "All wards" + the four wards
        List<String> filterItems = new ArrayList<>();
        filterItems.add("All wards");
        Collections.addAll(filterItems, wards);
        ArrayAdapter<String> filterAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, filterItems);
        filterAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spFilterWard.setAdapter(filterAdapter);
        spFilterWard.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> p, View v, int pos, long id) { startListening(); }
            @Override public void onNothingSelected(AdapterView<?> p) { }
        });
    }

    // ---------------------------------------------------------------- READ (real time)
    /** Attaches a real-time listener. Re-run whenever a filter changes. */
    private void startListening() {
        if (registration != null) registration.remove();

        final String ward = spFilterWard.getSelectedItemPosition() == 0
                ? null : spFilterWard.getSelectedItem().toString();
        final boolean onlyAdmitted = swAdmittedOnly.isChecked();

        Query q = db.collection(COLLECTION);
        if (ward != null) q = q.whereEqualTo("ward", ward);            // EXTENSION: ward filter
        if (onlyAdmitted) q = q.whereEqualTo("admitted", true);        // EXTENSION: admitted only
        final boolean unfiltered = (ward == null && !onlyAdmitted);

        registration = q.addSnapshotListener((snap, e) -> {
            if (e != null || snap == null) {
                // Firestore failed: fall back to the local SQLite copy
                showList(localDb.getAll(ward, onlyAdmitted));
                tvStatus.setText("Cloud unavailable - showing local copy on this phone");
                return;
            }
            List<Patient> list = new ArrayList<>();
            for (DocumentSnapshot d : snap.getDocuments()) {
                Patient p = d.toObject(Patient.class);
                if (p != null) { p.setPatientId(d.getId()); list.add(p); }
            }
            showList(list);
            // Only an unfiltered snapshot is a complete register, so only then refresh the local copy.
            if (unfiltered) localDb.replaceAll(list);

            String src = snap.getMetadata().isFromCache() ? "Offline copy (local cache)" : "Live from Firestore";
            if (snap.getMetadata().hasPendingWrites()) src += " - changes waiting to sync";
            tvStatus.setText(src);
        });
    }

    private void showList(List<Patient> list) {
        Collections.sort(list, (a, b) -> a.getPatientId().compareTo(b.getPatientId()));
        adapter.setItems(list);
        tvCount.setText(list.size() + " patient(s)");
    }

    // ---------------------------------------------------------------- CREATE
    private void addPatient() {
        Patient p = readValidatedPatient();
        if (p == null) return;
        DocumentReference ref = db.collection(COLLECTION).document(p.getPatientId());

        if (!isOnline()) {   // cannot read the server: check the local copy instead
            if (localDb.exists(p.getPatientId())) { tilId.setError("Patient ID already exists"); return; }
            ref.set(p);                 // queued by Firestore, sent when the network returns
            localDb.upsert(p);
            toast("Saved on this phone. It will sync when online.");
            clearForm();
            return;
        }
        // Read first so an existing patient is never overwritten
        ref.get().addOnSuccessListener(doc -> {
            if (doc.exists()) { tilId.setError("Patient ID already exists"); return; }
            ref.set(p).addOnSuccessListener(v -> { toast("Patient registered"); clearForm(); })
                    .addOnFailureListener(err -> toast("Save failed: " + err.getMessage()));
        }).addOnFailureListener(err -> toast("Could not check the ID: " + err.getMessage()));
    }

    // ---------------------------------------------------------------- READ (search by ID)
    private void searchPatient() {
        clearErrors();
        String id = idText();
        String err = Validator.patientId(id);
        if (err != null) { tilId.setError(err); return; }

        if (!isOnline()) { showSearchResult(localDb.get(id), true); return; }
        db.collection(COLLECTION).document(id).get()
                .addOnSuccessListener(doc -> {
                    Patient p = doc.toObject(Patient.class);
                    if (p != null) p.setPatientId(doc.getId());
                    showSearchResult(p, false);
                })
                .addOnFailureListener(e -> showSearchResult(localDb.get(id), true));
    }

    private void showSearchResult(Patient p, boolean fromLocal) {
        if (p == null) { toast("No patient with that ID"); return; }
        fillForm(p);
        toast(fromLocal ? "Found in local copy" : "Patient found");
    }

    // ---------------------------------------------------------------- UPDATE
    /** Changes only phone, ward and admission status, as the task requires. */
    private void updatePatient() {
        clearErrors();
        String id = idText();
        String idErr = Validator.patientId(id);
        if (idErr != null) { tilId.setError(idErr); return; }
        String phone = text(etPhone);
        String phoneErr = Validator.phone(phone);
        if (phoneErr != null) { tilPhone.setError(phoneErr); return; }
        String ward = spWard.getSelectedItem().toString();
        boolean admitted = swAdmitted.isChecked();

        if (!isOnline() && !localDb.exists(id)) { tilId.setError("Patient not found"); return; }

        Map<String, Object> changes = new HashMap<>();
        changes.put("phone", phone);
        changes.put("ward", ward);
        changes.put("admitted", admitted);

        db.collection(COLLECTION).document(id).update(changes)   // update() fails if the doc does not exist
                .addOnSuccessListener(v -> toast("Patient updated"))
                .addOnFailureListener(e -> toast("Update failed: " + e.getMessage()));
        localDb.updateDetails(id, phone, ward, admitted);
        if (!isOnline()) toast("Updated on this phone. It will sync when online.");
    }

    // ---------------------------------------------------------------- DELETE
    private void confirmDelete() {
        clearErrors();
        final String id = idText();
        String err = Validator.patientId(id);
        if (err != null) { tilId.setError(err); return; }
        new AlertDialog.Builder(this)
                .setTitle("Delete patient")
                .setMessage("Remove patient " + id + " permanently?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (d, w) -> {
                    db.collection(COLLECTION).document(id).delete()
                            .addOnSuccessListener(v -> toast("Patient deleted"))
                            .addOnFailureListener(e -> toast("Delete failed: " + e.getMessage()));
                    localDb.delete(id);
                    clearForm();
                }).show();
    }

    // ---------------------------------------------------------------- form helpers
    /** Validates every field, shows an error on each invalid one, returns null if any is invalid. */
    private Patient readValidatedPatient() {
        clearErrors();
        boolean ok = true;
        String id = idText(), name = text(etName).trim(), age = text(etAge), phone = text(etPhone);

        String e;
        if ((e = Validator.patientId(id)) != null) { tilId.setError(e); ok = false; }
        if ((e = Validator.fullName(name)) != null) { tilName.setError(e); ok = false; }
        if ((e = Validator.age(age)) != null) { tilAge.setError(e); ok = false; }
        if ((e = Validator.phone(phone)) != null) { tilPhone.setError(e); ok = false; }

        String gender = null;
        int checked = rgGender.getCheckedRadioButtonId();
        if (checked == R.id.rbFemale) gender = "Female";
        else if (checked == R.id.rbMale) gender = "Male";
        else { tvGenderError.setText("Select Female or Male"); tvGenderError.setVisibility(View.VISIBLE); ok = false; }

        if (!ok) return null;
        return new Patient(id, name, gender, Integer.parseInt(age.trim()), phone,
                spWard.getSelectedItem().toString(), swAdmitted.isChecked());
    }

    private void fillForm(Patient p) {
        clearErrors();
        etId.setText(p.getPatientId()); etName.setText(p.getFullName());
        etAge.setText(String.valueOf(p.getAge())); etPhone.setText(p.getPhone());
        if ("Female".equals(p.getGender())) rgGender.check(R.id.rbFemale);
        else if ("Male".equals(p.getGender())) rgGender.check(R.id.rbMale);
        else rgGender.clearCheck();
        for (int i = 0; i < wards.length; i++) if (wards[i].equals(p.getWard())) spWard.setSelection(i);
        swAdmitted.setChecked(p.isAdmitted());
    }

    private void clearForm() {
        clearErrors();
        etId.setText(""); etName.setText(""); etAge.setText(""); etPhone.setText("");
        rgGender.clearCheck(); spWard.setSelection(0); swAdmitted.setChecked(false);
    }

    private void clearErrors() {
        tilId.setError(null); tilName.setError(null); tilAge.setError(null); tilPhone.setError(null);
        tvGenderError.setVisibility(View.GONE);
    }

    private String text(TextInputEditText et) { return et.getText() == null ? "" : et.getText().toString(); }
    private String idText() { return text(etId).trim().toUpperCase(Locale.ROOT); }
    private void toast(String m) { Toast.makeText(this, m, Toast.LENGTH_SHORT).show(); }

    private boolean isOnline() {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
        NetworkCapabilities c = cm.getNetworkCapabilities(cm.getActiveNetwork());
        return c != null && c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (registration != null) registration.remove();   // stop the real-time listener
        localDb.close();
    }
}
