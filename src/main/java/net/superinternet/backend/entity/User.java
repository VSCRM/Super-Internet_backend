package net.superinternet.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Entity
@Table(name = "users")
@Getter
@Setter
@NoArgsConstructor
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String email;

    // BCrypt hash - null for accounts that only sign via Google
    @Column(name = "password_hash")
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Role role;

    // Stable Google account identifier (the "sub" claim); null for password-only accounts
    @Column(name = "google_id")
    private String googleId;

    private String phone;
    private String fio;
    private String name;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal balance = BigDecimal.ZERO;

    @Column(name = "last_payment_date")
    private Instant lastPaymentDate;

    @Column(name = "is_recurring", nullable = false)
    private boolean recurring;

    @Column(name = "unread_messages", nullable = false)
    private int unreadMessages;

    @Enumerated(EnumType.STRING)
    @Column(name = "equipment_status")
    private EquipmentStatus equipmentStatus;

    @Column(name = "connection_approved", nullable = false)
    private boolean connectionApproved;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createAt = Instant.now();
}
