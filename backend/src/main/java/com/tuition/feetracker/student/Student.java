package com.tuition.feetracker.student;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** A child attending the centre, with the parent's contact details. */
@Entity
@Table(name = "students")
public class Student {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(name = "parent_name", nullable = false)
    private String parentName;

    @Column(name = "parent_phone", nullable = false)
    private String parentPhone;

    @Column(name = "parent_email")
    private String parentEmail;

    @Column(nullable = false)
    private boolean active = true;

    public Long getId() { return id; }
    public String getName() { return name; }
    public String getParentName() { return parentName; }
    public String getParentPhone() { return parentPhone; }
    public String getParentEmail() { return parentEmail; }
    public boolean isActive() { return active; }

    public void setName(String name) { this.name = name; }
    public void setParentName(String parentName) { this.parentName = parentName; }
    public void setParentPhone(String parentPhone) { this.parentPhone = parentPhone; }
    public void setParentEmail(String parentEmail) { this.parentEmail = parentEmail; }
    public void setActive(boolean active) { this.active = active; }
}
