package com.smartlocalservice.receiver.domain;

import com.smartlocalservice.common.domain.BaseEntity;
import com.smartlocalservice.user.domain.User;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "service_receivers")
public class ServiceReceiver extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, unique = true)
    private User user;

    @Column(name = "services_received_count", nullable = false)
    private Integer servicesReceivedCount = 0;

    @Column(name = "phone", length = 50)
    private String phone;

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public Integer getServicesReceivedCount() {
        return servicesReceivedCount;
    }

    public void setServicesReceivedCount(Integer servicesReceivedCount) {
        this.servicesReceivedCount = servicesReceivedCount;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }
}
