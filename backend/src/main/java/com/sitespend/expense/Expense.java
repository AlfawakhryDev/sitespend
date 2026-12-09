package com.sitespend.expense;

import com.sitespend.project.Project;
import com.sitespend.user.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "expenses")
public class Expense {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "project_id")
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "submitted_by")
    private User submittedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    @Column(nullable = false)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ExpenseCategory category;

    @Column(nullable = false, precision = 14, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ExpenseStatus status;

    @Column(name = "review_note")
    private String reviewNote;

    private String vendor;

    @Column(name = "expense_date", nullable = false)
    private LocalDate expenseDate;

    @Column(name = "receipt_key")
    private String receiptKey;

    @Column(name = "ai_flag_level")
    private String aiFlagLevel;

    @Column(name = "ai_flag_reason")
    private String aiFlagReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    protected Expense() {
    }

    public Expense(Project project, User submittedBy, String description, ExpenseCategory category,
                   BigDecimal amount) {
        this(project, submittedBy, description, category, amount, null, LocalDate.now(), null);
    }

    public Expense(Project project, User submittedBy, String description, ExpenseCategory category,
                   BigDecimal amount, String vendor, LocalDate expenseDate, String receiptKey) {
        this.project = project;
        this.submittedBy = submittedBy;
        this.description = description;
        this.category = category;
        this.amount = amount;
        this.vendor = vendor;
        this.expenseDate = expenseDate;
        this.receiptKey = receiptKey;
        this.status = ExpenseStatus.PENDING;
        this.createdAt = Instant.now();
    }

    public void approve(User reviewer) {
        review(reviewer, ExpenseStatus.APPROVED, null);
    }

    public void reject(User reviewer, String note) {
        review(reviewer, ExpenseStatus.REJECTED, note);
    }

    private void review(User reviewer, ExpenseStatus outcome, String note) {
        if (status != ExpenseStatus.PENDING) {
            throw new IllegalStateException("Expense " + id + " was already " + status.name().toLowerCase());
        }
        this.status = outcome;
        this.reviewedBy = reviewer;
        this.reviewNote = note;
        this.reviewedAt = Instant.now();
    }

    /** Stores the AI (or duplicate-check) review result shown to finance in the approval queue. */
    public void flag(String level, String reason) {
        this.aiFlagLevel = level;
        this.aiFlagReason = reason == null ? null : reason.substring(0, Math.min(reason.length(), 400));
    }

    public String getVendor() {
        return vendor;
    }

    public LocalDate getExpenseDate() {
        return expenseDate;
    }

    public String getReceiptKey() {
        return receiptKey;
    }

    public String getAiFlagLevel() {
        return aiFlagLevel;
    }

    public String getAiFlagReason() {
        return aiFlagReason;
    }

    public Long getId() {
        return id;
    }

    public Project getProject() {
        return project;
    }

    public User getSubmittedBy() {
        return submittedBy;
    }

    public User getReviewedBy() {
        return reviewedBy;
    }

    public String getDescription() {
        return description;
    }

    public ExpenseCategory getCategory() {
        return category;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public ExpenseStatus getStatus() {
        return status;
    }

    public String getReviewNote() {
        return reviewNote;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getReviewedAt() {
        return reviewedAt;
    }
}
