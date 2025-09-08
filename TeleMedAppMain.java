package demo;

import java.time.*;
import java.util.*;

enum Role { DOCTOR, PATIENT }
enum ConsultationStatus { SCHEDULED, IN_PROGRESS, COMPLETED, CANCELLED }


abstract class User {
    private static int SEQ = 1000;

    private final int id;
    private String name;
    private String email;
    private final Role role;

    
    private LocalDate createdOn;
    private boolean active;

    protected User(String name, String email, Role role) {
        this.id = ++SEQ;
        this.name = Objects.requireNonNull(name);
        this.email = Objects.requireNonNull(email);
        this.role = Objects.requireNonNull(role);
        this.createdOn = LocalDate.now();
        this.active = true;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = Objects.requireNonNull(name); }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = Objects.requireNonNull(email); }
    public Role getRole() { return role; }
    public LocalDate getCreatedOn() { return createdOn; }
    public boolean isActive() { return active; }
    public void deactivate() { this.active = false; }

   
    public String displayProfile() {
        return String.format("User[id=%d, name=%s, email=%s, role=%s]", id, name, email, role);
    }

   
    @Override public String toString() { return displayProfile(); }
}


class Patient extends User {
    private int age;
    private String gender;
    private final List<Consultation> consultations = new ArrayList<>();
    private final List<Prescription> prescriptions = new ArrayList<>();

    public Patient(String name, String email, int age, String gender) {
        super(name, email, Role.PATIENT);
        this.age = age; this.gender = gender;
    }

    
    public int getAge() { return age; }
    public void setAge(int age) { this.age = age; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public List<Consultation> getConsultations() { return Collections.unmodifiableList(consultations); }
    public List<Prescription> getPrescriptions() { return Collections.unmodifiableList(prescriptions); }

    void addConsultation(Consultation c) { consultations.add(c); }
    void addPrescription(Prescription p) { prescriptions.add(p); }

    @Override
    public String displayProfile() {
        return String.format("Patient #%d: %s (%s, %d yrs)", getId(), getName(), getGender(), getAge());
    }
}


class Doctor extends User {
    private String specialization;
    private String licenseNo;

    
    private final Map<DayOfWeek, List<LocalTime>> weeklyTemplate = new EnumMap<>(DayOfWeek.class);
   
    private final Set<LocalDateTime> bookedSlots = new TreeSet<>();

    public Doctor(String name, String email, String specialization, String licenseNo) {
        super(name, email, Role.DOCTOR);
        this.specialization = specialization;
        this.licenseNo = licenseNo;
    }

   
    public String getSpecialization() { return specialization; }
    public void setSpecialization(String specialization) { this.specialization = specialization; }
    public String getLicenseNo() { return licenseNo; }
    public void setLicenseNo(String licenseNo) { this.licenseNo = licenseNo; }
    public Map<DayOfWeek, List<LocalTime>> getWeeklyTemplate() { return weeklyTemplate; }
    public Set<LocalDateTime> getBookedSlots() { return Collections.unmodifiableSet(bookedSlots); }

    
    public void addTemplateSlot(DayOfWeek day, LocalTime time) {
        weeklyTemplate.computeIfAbsent(day, d -> new ArrayList<>()).add(time);
        weeklyTemplate.get(day).sort(Comparator.naturalOrder());
    }

    public boolean bookSlot(LocalDateTime dateTime) {
        Objects.requireNonNull(dateTime);
        if (bookedSlots.contains(dateTime)) return false;
        bookedSlots.add(dateTime);
        return true;
    }

   
    public Optional<LocalDateTime> bookSlot(DayOfWeek day, int slotIndex) {
        List<LocalTime> times = weeklyTemplate.getOrDefault(day, List.of());
        if (slotIndex < 0 || slotIndex >= times.size()) return Optional.empty();
        LocalDate next = LocalDate.now();
        while (next.getDayOfWeek() != day) next = next.plusDays(1);
        LocalDateTime candidate = LocalDateTime.of(next, times.get(slotIndex));
        
        if (candidate.isBefore(LocalDateTime.now())) candidate = candidate.plusWeeks(1);
        while (bookedSlots.contains(candidate)) candidate = candidate.plusWeeks(1);
        bookedSlots.add(candidate);
        return Optional.of(candidate);
    }

    @Override
    public String displayProfile() {
        return String.format("Dr. %s [%s] (Lic:%s) — Booked:%d slots", getName(), specialization, licenseNo, bookedSlots.size());
    }

  
    public void printSchedule() {
        System.out.println("\n=== Schedule for Dr. " + getName() + " ===");
        if (bookedSlots.isEmpty()) { System.out.println("No appointments."); return; }
        bookedSlots.stream().sorted().forEach(dt -> System.out.println(" • " + dt));
    }
}


class Consultation {
    private static int SEQ = 5000;

    private final int consultId;
    private final Doctor doctor;
    private final Patient patient;
    private LocalDateTime dateTime;
    private String notes;
    private ConsultationStatus status;
    private Prescription prescription; 

   
    private final LocalDate createdOn;

    public Consultation(Doctor doctor, Patient patient, LocalDateTime dateTime) {
        this.consultId = ++SEQ;
        this.doctor = Objects.requireNonNull(doctor);
        this.patient = Objects.requireNonNull(patient);
        this.dateTime = Objects.requireNonNull(dateTime);
        this.status = ConsultationStatus.SCHEDULED;
        this.notes = "";
        this.createdOn = LocalDate.now();
    }

    
    public void startConsult() {
        if (status != ConsultationStatus.SCHEDULED) {
            throw new IllegalStateException("Consultation cannot be started from status: " + status);
        }
        status = ConsultationStatus.IN_PROGRESS;
    }

    public void addDiagnosis(String note) {
        if (status != ConsultationStatus.IN_PROGRESS) {
            throw new IllegalStateException("Add diagnosis only while IN_PROGRESS");
        }
        notes = notes + (notes.isEmpty()? "" : "\n") + Objects.requireNonNull(note);
    }

    public void completeConsult() {
        if (status != ConsultationStatus.IN_PROGRESS) {
            throw new IllegalStateException("Only IN_PROGRESS can be completed");
        }
        status = ConsultationStatus.COMPLETED;
    }

    public void cancel(String reason) {
        if (status == ConsultationStatus.COMPLETED) {
            throw new IllegalStateException("Cannot cancel a completed consultation");
        }
        status = ConsultationStatus.CANCELLED;
        notes = notes + (notes.isEmpty()? "" : "\n") + "[CANCELLED] " + reason;
    }

    public Prescription issuePrescription(LocalDate validityTill) {
        if (status != ConsultationStatus.IN_PROGRESS && status != ConsultationStatus.COMPLETED) {
            throw new IllegalStateException("Prescription can be issued only during/after consult");
        }
        if (this.prescription != null) {
            throw new IllegalStateException("Prescription already exists for this consultation");
        }
        this.prescription = new Prescription(this, validityTill);
        patient.addPrescription(this.prescription);
        return this.prescription;
    }

    
    public int getConsultId() { return consultId; }
    public Doctor getDoctor() { return doctor; }
    public Patient getPatient() { return patient; }
    public LocalDateTime getDateTime() { return dateTime; }
    public void reschedule(LocalDateTime newDT) {
        if (status != ConsultationStatus.SCHEDULED) throw new IllegalStateException("Only SCHEDULED can be rescheduled");
        this.dateTime = Objects.requireNonNull(newDT);
    }
    public String getNotes() { return notes; }
    public ConsultationStatus getStatus() { return status; }
    public Optional<Prescription> getPrescription() { return Optional.ofNullable(prescription); }

    @Override
    public String toString() {
        return String.format("Consultation[%d] %s with Dr.%s for %s at %s (%s)",
                consultId, status, doctor.getName(), patient.getName(), dateTime, createdOn);
    }
}

class Prescription {
    private static int SEQ = 9000;

    private final int rxId;
    private final Consultation consultation;
    private final Map<String, String> medicines = new LinkedHashMap<>();
    private final LocalDate validityTill;
    private boolean locked; 

    
    private final LocalDate issuedOn;

    public Prescription(Consultation consultation, LocalDate validityTill) {
        this.rxId = ++SEQ;
        this.consultation = Objects.requireNonNull(consultation);
        this.validityTill = Objects.requireNonNull(validityTill);
        this.issuedOn = LocalDate.now();
        this.locked = false;
    }

    private void ensureEditable() {
        if (locked) throw new IllegalStateException("Prescription is locked");
        if (!isValid()) throw new IllegalStateException("Prescription validity expired");
    }

    public void addMedicine(String name, String dosage) {
        ensureEditable();
        medicines.put(Objects.requireNonNull(name), Objects.requireNonNull(dosage));
    }

    public void removeMedicine(String name) {
        ensureEditable();
        medicines.remove(name);
    }

    public void issue() { this.locked = true; }

    public boolean isValid() { return !LocalDate.now().isAfter(validityTill); }

    // Getters
    public int getRxId() { return rxId; }
    public Consultation getConsultation() { return consultation; }
    public Map<String,String> getMedicines() { return Collections.unmodifiableMap(medicines); }
    public LocalDate getValidityTill() { return validityTill; }
    public boolean isLocked() { return locked; }
    public LocalDate getIssuedOn() { return issuedOn; }

    @Override
    public String toString() {
        return "Prescription #" + rxId + " (valid till " + validityTill + ")\n" +
                medicines.entrySet().stream()
                        .map(e -> "  - " + e.getKey() + ": " + e.getValue())
                        .reduce("", (a,b) -> a + b + "\n");
    }
}


public class TeleMedAppMain {
    public static void main(String[] args) {
        System.out.println("==== Telemedicine Console Demo ====");

        Doctor d1 = new Doctor("Aarav Mehta", "aarav@care.org", "Cardiology", "MH-12345");
        Doctor d2 = new Doctor("Sara Khan", "sara@care.org", "Dermatology", "DL-98765");

     
        for (DayOfWeek dow : List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
                                     DayOfWeek.THURSDAY, DayOfWeek.FRIDAY)) {
            d1.addTemplateSlot(dow, LocalTime.of(9,0));
            d1.addTemplateSlot(dow, LocalTime.of(9,30));
            d1.addTemplateSlot(dow, LocalTime.of(10,0));
            d2.addTemplateSlot(dow, LocalTime.of(14,0));
            d2.addTemplateSlot(dow, LocalTime.of(14,30));
        }

        Patient p1 = new Patient("Riya Patel", "riya@mail.com", 29, "Female");
        Patient p2 = new Patient("Vikram Singh", "vikram@mail.com", 41, "Male");

        
        List<User> users = List.of(d1, d2, p1, p2);
        System.out.println("\n-- Registered Users --");
        users.forEach(u -> System.out.println(u.displayProfile()));

        LocalDateTime dt1 = LocalDateTime.now().plusDays(1).withHour(9).withMinute(0).withSecond(0).withNano(0);
        boolean booked1 = d1.bookSlot(dt1);
        System.out.println("\nBooking exact slot for Dr." + d1.getName() + " on " + dt1 + ": " + (booked1?"OK":"FAILED"));

        Consultation c1 = new Consultation(d1, p1, dt1);
        p1.addConsultation(c1);

     
        Optional<LocalDateTime> dt2Opt = d2.bookSlot(DayOfWeek.WEDNESDAY, 1); // 14:30 next Wednesday
        LocalDateTime dt2 = dt2Opt.orElseThrow();
        System.out.println("Booking by template for Dr." + d2.getName() + " -> " + dt2);
        Consultation c2 = new Consultation(d2, p2, dt2);
        p2.addConsultation(c2);

     
        System.out.println("\n-- Starting Consultation #" + c1.getConsultId() + " --");
        c1.startConsult();
        c1.addDiagnosis("Chest pain for 2 weeks; ECG advised");
        c1.addDiagnosis("Probable angina; start low-dose aspirin");
        Prescription rx1 = c1.issuePrescription(LocalDate.now().plusDays(30));
        rx1.addMedicine("Aspirin 75mg", "1-0-1 after food for 30 days");
        rx1.addMedicine("Atorvastatin 10mg", "0-0-1 at bedtime");
        rx1.issue();
        c1.completeConsult();
        System.out.println("Consult #" + c1.getConsultId() + " completed.\n" + rx1);

        
        Optional<LocalDateTime> followDtOpt = d1.bookSlot(DayOfWeek.MONDAY, 2); 
        LocalDateTime followDt = followDtOpt.orElseThrow();
        Consultation followUp = new Consultation(d1, p1, followDt);
        p1.addConsultation(followUp);
        System.out.println("Follow-up booked for " + p1.getName() + " on " + followDt);

      
        System.out.println("\n-- Starting Consultation #" + c2.getConsultId() + " --");
        c2.startConsult();
        c2.addDiagnosis("Acne vulgaris; prescribe topical retinoid");
        Prescription rx2 = c2.issuePrescription(LocalDate.now().plusDays(15));
        rx2.addMedicine("Adapalene 0.1% gel", "Apply nightly, pea-sized");
       
        c2.cancel("Patient unavailable; to be rescheduled");
        System.out.println(c2);

       
        d1.printSchedule();
        d2.printSchedule();

        System.out.println("\n=== Prescription History for " + p1.getName() + " ===");
        p1.getPrescriptions().forEach(System.out::println);

        System.out.println("\n=== Prescription History for " + p2.getName() + " ===");
        if (p2.getPrescriptions().isEmpty()) System.out.println("No prescriptions yet.");
        p2.getPrescriptions().forEach(System.out::println);

  
        System.out.println("\n=== Consultations for " + p1.getName() + " ===");
        p1.getConsultations().forEach(System.out::println);

        System.out.println("\n=== Consultations for " + p2.getName() + " ===");
        p2.getConsultations().forEach(System.out::println);

        System.out.println("\nDone.\n");
    }
}
