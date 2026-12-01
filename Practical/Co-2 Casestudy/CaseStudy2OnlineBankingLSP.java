import java.util.*;

/**
 * Case Study 2: Online Banking System - Liskov Substitution Principle (LSP)
 * Compile: javac CaseStudy2OnlineBankingLSP.java
 * Run:     java CaseStudy2OnlineBankingLSP
 */
public class CaseStudy2OnlineBankingLSP {

    // ---------- 1. LEGACY HIERARCHY DEMONSTRATING LSP VIOLATIONS ----------
    static class LegacyBankAccount {
        protected double balance;
        LegacyBankAccount(double balance) { this.balance = balance; }
        void deposit(double amount) { balance += amount; }
        void withdraw(double amount) {
            if (amount > balance) throw new IllegalArgumentException("Insufficient funds");
            balance -= amount;
        }
        double getBalance() { return balance; }
    }

    static class LegacyFixedDepositAccount extends LegacyBankAccount {
        LegacyFixedDepositAccount(double balance) { super(balance); }
        @Override
        void withdraw(double amount) {
            throw new UnsupportedOperationException("FD cannot be withdrawn before maturity!");
        }
    }

    static class LegacyNoInterestSavings extends LegacyBankAccount {
        LegacyNoInterestSavings(double balance) { super(balance); }
        void applyAnnualInterest() {
            // Empty overridden method (LSP violation: silent no-op)
        }
    }

    // ---------- 2. REDESIGNED LSP-COMPLIANT HIERARCHY ----------
    interface Account {
        String accountNumber();
        String holderName();
        double getBalance();
        void deposit(double amount);
    }

    interface WithdrawableAccount extends Account {
        void withdraw(double amount);
        double maxWithdrawableAmount();
    }

    interface InterestBearingAccount extends Account {
        double calculateInterest();
        void applyInterest();
    }

    abstract static class AbstractAccount implements Account {
        private final String accountNumber;
        private final String holderName;
        protected double balance;

        protected AbstractAccount(String accountNumber, String holderName, double initialBalance) {
            if (accountNumber == null || accountNumber.isBlank()) throw new IllegalArgumentException("Account number required");
            if (holderName == null || holderName.isBlank()) throw new IllegalArgumentException("Holder name required");
            if (initialBalance < 0) throw new IllegalArgumentException("Initial balance cannot be negative");
            this.accountNumber = accountNumber;
            this.holderName = holderName;
            this.balance = initialBalance;
        }

        @Override public String accountNumber() { return accountNumber; }
        @Override public String holderName() { return holderName; }
        @Override public double getBalance() { return balance; }

        @Override
        public void deposit(double amount) {
            if (amount <= 0) throw new IllegalArgumentException("Deposit must be positive");
            balance += amount;
        }
    }

    static final class SavingsAccount extends AbstractAccount implements WithdrawableAccount, InterestBearingAccount {
        private final double interestRate;
        private final double minBalance;

        SavingsAccount(String accNo, String holder, double balance, double interestRate, double minBalance) {
            super(accNo, holder, balance);
            if (balance < minBalance) throw new IllegalArgumentException("Below minimum balance");
            this.interestRate = interestRate;
            this.minBalance = minBalance;
        }

        @Override public double maxWithdrawableAmount() { return Math.max(0.0, balance - minBalance); }

        @Override
        public void withdraw(double amount) {
            if (amount <= 0) throw new IllegalArgumentException("Withdrawal must be positive");
            if (amount > maxWithdrawableAmount()) throw new IllegalStateException("Exceeds withdrawable limit");
            balance -= amount;
        }

        @Override public double calculateInterest() { return balance * interestRate; }
        @Override public void applyInterest() { balance += calculateInterest(); }
    }

    static final class CurrentAccount extends AbstractAccount implements WithdrawableAccount {
        private final double overdraftLimit;

        CurrentAccount(String accNo, String holder, double balance, double overdraftLimit) {
            super(accNo, holder, balance);
            if (overdraftLimit < 0) throw new IllegalArgumentException("Overdraft cannot be negative");
            this.overdraftLimit = overdraftLimit;
        }

        @Override public double maxWithdrawableAmount() { return balance + overdraftLimit; }

        @Override
        public void withdraw(double amount) {
            if (amount <= 0) throw new IllegalArgumentException("Withdrawal must be positive");
            if (amount > maxWithdrawableAmount()) throw new IllegalStateException("Overdraft limit exceeded");
            balance -= amount;
        }
    }

    static final class FixedDepositAccount extends AbstractAccount implements InterestBearingAccount {
        private final double interestRate;
        private final int tenureMonths;

        FixedDepositAccount(String accNo, String holder, double principal, double interestRate, int tenureMonths) {
            super(accNo, holder, principal);
            if (principal <= 0 || tenureMonths <= 0) throw new IllegalArgumentException("Invalid FD parameters");
            this.interestRate = interestRate;
            this.tenureMonths = tenureMonths;
        }

        public int tenureMonths() { return tenureMonths; }
        @Override public double calculateInterest() { return balance * interestRate * (tenureMonths / 12.0); }
        @Override public void applyInterest() { balance += calculateInterest(); }
    }

    // ---------- 3. SUBSTITUTABILITY VERIFICATION TESTS ----------
    static void testAccountDeposit(Account account) {
        double before = account.getBalance();
        account.deposit(500.0);
        if (Math.abs((before + 500.0) - account.getBalance()) > 1e-6)
            throw new AssertionError("Deposit contract broken for " + account.getClass().getSimpleName());
    }

    static void testWithdrawal(WithdrawableAccount account) {
        if (account.maxWithdrawableAmount() >= 200.0) {
            double before = account.getBalance();
            account.withdraw(200.0);
            if (Math.abs((before - 200.0) - account.getBalance()) > 1e-6)
                throw new AssertionError("Withdraw contract broken for " + account.getClass().getSimpleName());
        }
    }

    static void testInterest(InterestBearingAccount account) {
        double before = account.getBalance();
        double expectedInterest = account.calculateInterest();
        account.applyInterest();
        if (Math.abs((before + expectedInterest) - account.getBalance()) > 1e-6)
            throw new AssertionError("Interest contract broken for " + account.getClass().getSimpleName());
    }

    public static void main(String[] args) {
        System.out.println("=== Case Study 2: Online Banking System (LSP) ===");
        SavingsAccount savings = new SavingsAccount("SB-101", "Sreeharsha", 5000, 0.04, 1000);
        CurrentAccount current = new CurrentAccount("CA-202", "Shashank", 2000, 3000);
        FixedDepositAccount fd = new FixedDepositAccount("FD-303", "Sreeharsha", 10000, 0.075, 12);

        for (Account acc : List.of(savings, current, fd)) {
            testAccountDeposit(acc);
            System.out.println("Account substitution passed: " + acc.getClass().getSimpleName());
        }
        for (WithdrawableAccount wa : List.of(savings, current)) {
            testWithdrawal(wa);
            System.out.println("WithdrawableAccount substitution passed: " + wa.getClass().getSimpleName());
        }
        for (InterestBearingAccount ia : List.of(savings, fd)) {
            testInterest(ia);
            System.out.println("InterestBearingAccount substitution passed: " + ia.getClass().getSimpleName());
        }

        try {
            LegacyBankAccount legacyFd = new LegacyFixedDepositAccount(10000);
            legacyFd.withdraw(500);
        } catch (UnsupportedOperationException e) {
            System.out.println("Legacy LSP violation caught: " + e.getMessage());
        }
    }
}
