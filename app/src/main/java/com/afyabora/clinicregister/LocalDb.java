package com.afyabora.clinicregister;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * LOCAL COPY of the register (SQLite on the phone). Firestore stays the source of truth;
 * this mirror lets staff search and view patients even when Firestore cannot be reached.
 */
public class LocalDb extends SQLiteOpenHelper {
    private static final String TABLE = "patients";

    public LocalDb(Context c) { super(c, "clinic_local.db", null, 1); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " (id TEXT PRIMARY KEY, name TEXT, gender TEXT, "
                + "age INTEGER, phone TEXT, ward TEXT, admitted INTEGER)");
    }
    @Override public void onUpgrade(SQLiteDatabase db, int o, int n) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLE); onCreate(db);
    }

    private ContentValues values(Patient p) {
        ContentValues v = new ContentValues();
        v.put("id", p.getPatientId()); v.put("name", p.getFullName()); v.put("gender", p.getGender());
        v.put("age", p.getAge()); v.put("phone", p.getPhone()); v.put("ward", p.getWard());
        v.put("admitted", p.isAdmitted() ? 1 : 0);
        return v;
    }
    private Patient from(Cursor c) {
        return new Patient(c.getString(0), c.getString(1), c.getString(2), c.getInt(3),
                c.getString(4), c.getString(5), c.getInt(6) == 1);
    }

    /** Replace the whole mirror with the latest full snapshot from Firestore. */
    public void replaceAll(List<Patient> list) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            db.delete(TABLE, null, null);
            for (Patient p : list) db.insertWithOnConflict(TABLE, null, values(p), SQLiteDatabase.CONFLICT_REPLACE);
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }
    public void upsert(Patient p) {
        getWritableDatabase().insertWithOnConflict(TABLE, null, values(p), SQLiteDatabase.CONFLICT_REPLACE);
    }
    public void updateDetails(String id, String phone, String ward, boolean admitted) {
        ContentValues v = new ContentValues();
        v.put("phone", phone); v.put("ward", ward); v.put("admitted", admitted ? 1 : 0);
        getWritableDatabase().update(TABLE, v, "id=?", new String[]{id});
    }
    public void delete(String id) { getWritableDatabase().delete(TABLE, "id=?", new String[]{id}); }

    public Patient get(String id) {
        try (Cursor c = getReadableDatabase().query(TABLE, null, "id=?", new String[]{id}, null, null, null)) {
            return c.moveToFirst() ? from(c) : null;
        }
    }
    public boolean exists(String id) { return get(id) != null; }

    /** ward == null means all wards; admittedOnly mirrors the "Show admitted only" switch. */
    public List<Patient> getAll(String ward, boolean admittedOnly) {
        StringBuilder where = new StringBuilder("1=1");
        List<String> args = new ArrayList<>();
        if (ward != null) { where.append(" AND ward=?"); args.add(ward); }
        if (admittedOnly) where.append(" AND admitted=1");
        List<Patient> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query(TABLE, null, where.toString(),
                args.toArray(new String[0]), null, null, "id ASC")) {
            while (c.moveToNext()) out.add(from(c));
        }
        return out;
    }
}
