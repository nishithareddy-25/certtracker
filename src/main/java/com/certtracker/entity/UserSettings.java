package com.certtracker.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "user_settings")
public class UserSettings {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private UserAccount user;

    @Column(nullable = false)
    private int warningDays = 30;

    @Column(nullable = false)
    private int collapseDays = 3;

    @Column(nullable = false)
    private boolean enableMailAlerts = true;

    @Column(nullable = false)
    private boolean enableSmsAlerts = false;

    public UserSettings() {
    }

    public Long getId() {
        return id;
    }

    public UserAccount getUser() {
        return user;
    }

    public void setUser(UserAccount user) {
        this.user = user;
    }

    public int getWarningDays() {
        return warningDays;
    }

    public void setWarningDays(int warningDays) {
        this.warningDays = warningDays;
    }

    public int getCollapseDays() {
        return collapseDays;
    }

    public void setCollapseDays(int collapseDays) {
        this.collapseDays = collapseDays;
    }

    public boolean isEnableMailAlerts() {
        return enableMailAlerts;
    }

    public void setEnableMailAlerts(boolean enableMailAlerts) {
        this.enableMailAlerts = enableMailAlerts;
    }

    public boolean isEnableSmsAlerts() {
        return enableSmsAlerts;
    }

    public void setEnableSmsAlerts(boolean enableSmsAlerts) {
        this.enableSmsAlerts = enableSmsAlerts;
    }
}
