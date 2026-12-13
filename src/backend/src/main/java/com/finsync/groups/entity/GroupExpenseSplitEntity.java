package com.finsync.groups.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "group_expense_splits")
public class GroupExpenseSplitEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "expense_id", nullable = false)
    private GroupExpenseEntity expense;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "member_id", nullable = false)
    private GroupMemberEntity member;

    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;

    @Column(name = "input_value", precision = 19, scale = 2)
    private BigDecimal inputValue;

    @Column(name = "split_order", nullable = false)
    private int splitOrder;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(nullable = false)
    private long version;

    protected GroupExpenseSplitEntity() {
    }

    public GroupExpenseSplitEntity(
        GroupExpenseEntity expense,
        GroupMemberEntity member,
        BigDecimal amount,
        BigDecimal inputValue,
        int splitOrder,
        Instant now
    ) {
        this.expense = expense;
        this.member = member;
        this.amount = amount;
        this.inputValue = inputValue;
        this.splitOrder = splitOrder;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public Long getId() {
        return id;
    }

    public GroupExpenseEntity getExpense() {
        return expense;
    }

    public GroupMemberEntity getMember() {
        return member;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public BigDecimal getInputValue() {
        return inputValue;
    }

    public int getSplitOrder() {
        return splitOrder;
    }
}
