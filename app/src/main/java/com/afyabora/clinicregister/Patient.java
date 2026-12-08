package com.afyabora.clinicregister;

/**
 * Model class. Firestore needs a public no-argument constructor plus public getters/setters
 * so it can create the object by reflection (toObject) and read/write its fields.
 */
public class Patient {
    private String patientId;
    private String fullName;
    private String gender;
    private int age;
    private String phone;
    private String ward;
    private boolean admitted;

    public Patient() { }   // required by Firestore

    public Patient(String patientId, String fullName, String gender, int age,
                   String phone, String ward, boolean admitted) {
        this.patientId = patientId; this.fullName = fullName; this.gender = gender;
        this.age = age; this.phone = phone; this.ward = ward; this.admitted = admitted;
    }

    public String getPatientId() { return patientId; }
    public void setPatientId(String patientId) { this.patientId = patientId; }
    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public int getAge() { return age; }
    public void setAge(int age) { this.age = age; }
    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }
    public String getWard() { return ward; }
    public void setWard(String ward) { this.ward = ward; }
    public boolean isAdmitted() { return admitted; }          // boolean uses isX()
    public void setAdmitted(boolean admitted) { this.admitted = admitted; }
}

