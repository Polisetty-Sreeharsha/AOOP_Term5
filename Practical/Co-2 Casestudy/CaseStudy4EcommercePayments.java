import java.time.Instant;
import java.util.*;
import java.util.function.Supplier;

/**
 * Case Study 4: E-Commerce Order Processing System - Contract Testing & Debugging
 * Compile: javac CaseStudy4EcommercePayments.java
 * Run:     java CaseStudy4EcommercePayments
 */
public class CaseStudy4EcommercePayments {

    enum PaymentStatus { SUCCESS, DECLINED, FAILED }

    record PaymentRequest(String orderId, double amount, String currency, String payerToken) {}

    record PaymentReceipt(String transactionId, String orderId, double chargedAmount,
                          PaymentStatus status, String message, Instant timestamp) {}

    /**
     * Contract:
     * - Preconditions: request != null; orderId non-blank; amount > 0 & finite; currency 3 chars;
     *   payerToken non-blank; orderId not already processed.
     * - Postconditions: returns non-null receipt matching orderId; SUCCESS implies non-blank transactionId
     *   and chargedAmount == request.amount(); non-SUCCESS implies chargedAmount == 0.0.
     * - Invariants: settledVolume increases by exact request.amount() iff status == SUCCESS.
     */
    interface PaymentProcessor {
        PaymentReceipt processPayment(PaymentRequest request);
        double totalSettledVolume();
        String providerName();
    }

    abstract static class AbstractPaymentProcessor implements PaymentProcessor {
        private final Set<String> processedOrders = new HashSet<>();
        private double settledVolume = 0.0;

        protected void checkPreconditions(PaymentRequest req) {
            Objects.requireNonNull(req, "PaymentRequest cannot be null");
            if (req.orderId() == null || req.orderId().isBlank())
                throw new IllegalArgumentException("Order ID is required");
            if (!Double.isFinite(req.amount()) || req.amount() <= 0.0)
                throw new IllegalArgumentException("Amount must be positive");
            if (req.currency() == null || req.currency().trim().length() != 3)
                throw new IllegalArgumentException("Currency must be 3-letter ISO code");
            if (req.payerToken() == null || req.payerToken().isBlank())
                throw new IllegalArgumentException("Payer token is required");
            if (processedOrders.contains(req.orderId()))
                throw new IllegalStateException("Duplicate orderId: " + req.orderId());
        }

        protected void settle(String orderId, double amount) {
            processedOrders.add(orderId);
            settledVolume += amount;
        }

        @Override public double totalSettledVolume() { return settledVolume; }
    }

    static final class CreditCardProcessor extends AbstractPaymentProcessor {
        @Override
        public PaymentReceipt processPayment(PaymentRequest req) {
            checkPreconditions(req);
            if (req.payerToken().startsWith("DECLINE_")) {
                return new PaymentReceipt(null, req.orderId(), 0.0, PaymentStatus.DECLINED, "Issuer declined", Instant.now());
            }
            settle(req.orderId(), req.amount());
            return new PaymentReceipt("CC-" + UUID.randomUUID(), req.orderId(), req.amount(), PaymentStatus.SUCCESS, "Card charged", Instant.now());
        }
        @Override public String providerName() { return "CreditCardProcessor"; }
    }

    static final class UpiProcessor extends AbstractPaymentProcessor {
        @Override
        public PaymentReceipt processPayment(PaymentRequest req) {
            checkPreconditions(req);
            if (!req.payerToken().contains("@")) {
                return new PaymentReceipt(null, req.orderId(), 0.0, PaymentStatus.FAILED, "Invalid UPI VPA", Instant.now());
            }
            if (req.payerToken().startsWith("DECLINE_")) {
                return new PaymentReceipt(null, req.orderId(), 0.0, PaymentStatus.DECLINED, "UPI PIN failed", Instant.now());
            }
            settle(req.orderId(), req.amount());
            return new PaymentReceipt("UPI-" + UUID.randomUUID(), req.orderId(), req.amount(), PaymentStatus.SUCCESS, "UPI settled", Instant.now());
        }
        @Override public String providerName() { return "UpiProcessor"; }
    }

    static final class NetBankingProcessor extends AbstractPaymentProcessor {
        @Override
        public PaymentReceipt processPayment(PaymentRequest req) {
            checkPreconditions(req);
            if (req.payerToken().startsWith("DECLINE_")) {
                return new PaymentReceipt(null, req.orderId(), 0.0, PaymentStatus.DECLINED, "Bank auth failed", Instant.now());
            }
            settle(req.orderId(), req.amount());
            return new PaymentReceipt("NB-" + UUID.randomUUID(), req.orderId(), req.amount(), PaymentStatus.SUCCESS, "NetBanking settled", Instant.now());
        }
        @Override public String providerName() { return "NetBankingProcessor"; }
    }

    /** Intentionally defective implementation for Q5 autopsy. */
    static final class DefectivePaymentProcessor implements PaymentProcessor {
        private double settled = 0.0;
        @Override
        public PaymentReceipt processPayment(PaymentRequest req) {
            settled += req.amount(); // Violates invariant & precondition
            if (req.payerToken() != null && req.payerToken().startsWith("DECLINE_")) {
                return new PaymentReceipt("TX-ERR", "WRONG-ID", req.amount(), PaymentStatus.DECLINED, "Declined", Instant.now());
            }
            return new PaymentReceipt(null, req.orderId(), req.amount(), PaymentStatus.SUCCESS, "OK", Instant.now());
        }
        @Override public double totalSettledVolume() { return settled; }
        @Override public String providerName() { return "DefectivePaymentProcessor"; }
    }

    static void runContractSuite(Supplier<PaymentProcessor> factory) {
        PaymentProcessor sample = factory.get();
        try {
            // 1. Negative amount precondition
            PaymentProcessor p1 = factory.get();
            try {
                p1.processPayment(new PaymentRequest("ORD-1", -100.0, "INR", "alice@upi"));
                throw new AssertionError("Accepted negative amount");
            } catch (IllegalArgumentException expected) { }

            // 2. Valid payment postcondition
            PaymentProcessor p2 = factory.get();
            PaymentReceipt r2 = p2.processPayment(new PaymentRequest("ORD-2", 1200.0, "INR", "alice@upi"));
            if (r2 == null || r2.status() != PaymentStatus.SUCCESS)
                throw new AssertionError("Expected SUCCESS receipt");
            if (r2.transactionId() == null || r2.transactionId().isBlank())
                throw new AssertionError("SUCCESS receipt missing transactionId");
            if (!"ORD-2".equals(r2.orderId()))
                throw new AssertionError("Order ID mismatch");
            if (Math.abs(p2.totalSettledVolume() - 1200.0) > 1e-6)
                throw new AssertionError("Settled volume mismatch");

            // 3. Declined payment invariant
            PaymentProcessor p3 = factory.get();
            PaymentReceipt r3 = p3.processPayment(new PaymentRequest("ORD-3", 500.0, "INR", "DECLINE_USER@upi"));
            if (r3.chargedAmount() != 0.0 || p3.totalSettledVolume() != 0.0)
                throw new AssertionError("Declined payment mutated settled volume or chargedAmount");

            // 4. Duplicate orderId idempotency check
            try {
                p2.processPayment(new PaymentRequest("ORD-2", 1200.0, "INR", "alice@upi"));
                throw new AssertionError("Duplicate orderId accepted");
            } catch (IllegalStateException expected) { }

            System.out.println(sample.providerName() + ": contract tests passed");
        } catch (AssertionError e) {
            System.out.println(sample.providerName() + " FAILED contract test: " + e.getMessage());
        }
    }

    public static void main(String[] args) {
        System.out.println("=== Case Study 4: E-Commerce Payment Contract Testing ===");
        runContractSuite(CreditCardProcessor::new);
        runContractSuite(UpiProcessor::new);
        runContractSuite(NetBankingProcessor::new);
        runContractSuite(DefectivePaymentProcessor::new);
    }
}
