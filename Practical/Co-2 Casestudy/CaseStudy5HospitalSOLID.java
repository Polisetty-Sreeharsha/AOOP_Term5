import java.util.*;
import java.util.function.Supplier;

/**
 * Case Study 5: Hospital Management System - Cost of Change & SOLID Principles
 * Compile: javac CaseStudy5HospitalSOLID.java
 * Run:     java CaseStudy5HospitalSOLID
 */
public class CaseStudy5HospitalSOLID {

    // ---------- DOMAIN MODELS ----------
    record Patient(String patientId, String name, int age, String department) {}
    record DiagnosticReport(String patientId, String testName, String findings, double cost) {}

    // ---------- SRP & DIP: REPOSITORY ABSTRACTION ----------
    interface PatientRepository {
        void save(Patient patient);
        Optional<Patient> findById(String patientId);
    }

    static final class InMemoryPatientRepository implements PatientRepository {
        private final Map<String, Patient> db = new HashMap<>();
        @Override public void save(Patient p) { db.put(p.patientId(), p); }
        @Override public Optional<Patient> findById(String id) { return Optional.ofNullable(db.get(id)); }
    }

    // ---------- OCP & STRATEGY PATTERN: BILLING ----------
    interface BillingStrategy {
        double payableAmount(double baseCost);
        String processPayment(String patientId, double finalAmount);
    }

    static final class CashBillingStrategy implements BillingStrategy {
        @Override public double payableAmount(double baseCost) { return baseCost; }
        @Override public String processPayment(String patientId, double amount) {
            return "Cash receipt INR " + amount + " for " + patientId;
        }
    }

    static final class InsuranceBillingStrategy implements BillingStrategy {
        private final double coverage;
        InsuranceBillingStrategy(double coverage) { this.coverage = coverage; }
        @Override public double payableAmount(double baseCost) { return baseCost * (1.0 - coverage); }
        @Override public String processPayment(String patientId, double amount) {
            return "Insurance (" + (int)(coverage * 100) + "% covered); Patient co-pay INR " + amount;
        }
    }

    static final class UpiBillingStrategy implements BillingStrategy {
        @Override public double payableAmount(double baseCost) { return baseCost; }
        @Override public String processPayment(String patientId, double amount) {
            return "UPI settled INR " + amount + " for " + patientId;
        }
    }

    // ---------- ISP, LSP & FACTORY PATTERN: DIAGNOSTICS ----------
    interface DiagnosticService {
        DiagnosticReport execute(String patientId);
    }

    static final class BloodTestService implements DiagnosticService {
        @Override public DiagnosticReport execute(String patientId) {
            return new DiagnosticReport(patientId, "Complete Blood Count", "Hb 14.3 g/dL (Normal)", 450.0);
        }
    }

    static final class MriScanService implements DiagnosticService {
        @Override public DiagnosticReport execute(String patientId) {
            return new DiagnosticReport(patientId, "Brain MRI", "No acute abnormality", 6500.0);
        }
    }

    static final class DiagnosticServiceFactory {
        private static final Map<String, Supplier<DiagnosticService>> SERVICES = Map.of(
                "BLOOD", BloodTestService::new,
                "MRI", MriScanService::new
        );

        static DiagnosticService getService(String type) {
            Supplier<DiagnosticService> s = SERVICES.get(type.toUpperCase());
            if (s == null) throw new IllegalArgumentException("Unknown diagnostic service: " + type);
            return s.get();
        }
    }

    // ---------- OBSERVER PATTERN: EXTERNAL INTEGRATIONS ----------
    interface HospitalEventObserver {
        void onEvent(String eventType, String details);
    }

    static final class AuditLoggerObserver implements HospitalEventObserver {
        @Override public void onEvent(String eventType, String details) {
            System.out.println("[AUDIT] " + eventType + " -> " + details);
        }
    }

    static final class ExternalHealthcareSyncObserver implements HospitalEventObserver {
        @Override public void onEvent(String eventType, String details) {
            System.out.println("[HL7-EHR-SYNC] " + eventType + " -> " + details);
        }
    }

    // ---------- DIP COORDINATOR ----------
    static final class HospitalManagementFacade {
        private final PatientRepository repository;
        private final List<HospitalEventObserver> observers = new ArrayList<>();

        HospitalManagementFacade(PatientRepository repository) {
            this.repository = repository;
        }

        void subscribe(HospitalEventObserver observer) { observers.add(observer); }

        private void publish(String event, String details) {
            for (HospitalEventObserver o : observers) o.onEvent(event, details);
        }

        void registerPatient(Patient patient) {
            repository.save(patient);
            publish("PATIENT_REGISTERED", patient.patientId() + " - " + patient.name());
        }

        DiagnosticReport orderDiagnosticAndBill(String patientId, String diagnosticType, BillingStrategy billing) {
            Patient p = repository.findById(patientId)
                    .orElseThrow(() -> new IllegalArgumentException("Patient not found: " + patientId));
            DiagnosticService service = DiagnosticServiceFactory.getService(diagnosticType);
            DiagnosticReport report = service.execute(p.patientId());
            double due = billing.payableAmount(report.cost());
            String paymentSummary = billing.processPayment(p.patientId(), due);
            publish("DIAGNOSTIC_BILLED", report.testName() + " | " + paymentSummary);
            return report;
        }
    }

    public static void main(String[] args) {
        System.out.println("=== Case Study 5: Hospital Management System (SOLID) ===");
        HospitalManagementFacade hospital = new HospitalManagementFacade(new InMemoryPatientRepository());
        hospital.subscribe(new AuditLoggerObserver());
        hospital.subscribe(new ExternalHealthcareSyncObserver());

        hospital.registerPatient(new Patient("P-101", "Polisetty Sreeharsha", 19, "Cardiology"));

        DiagnosticReport r1 = hospital.orderDiagnosticAndBill("P-101", "BLOOD", new UpiBillingStrategy());
        System.out.println("Generated: " + r1);

        DiagnosticReport r2 = hospital.orderDiagnosticAndBill("P-101", "MRI", new InsuranceBillingStrategy(0.80));
        System.out.println("Generated: " + r2);
    }
}
