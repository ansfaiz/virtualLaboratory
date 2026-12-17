package com.virtualLaboratory.security;

import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.User.AccountStatus;
import com.virtualLaboratory.entities.User.Role;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.User;

import java.util.Collection;
import java.util.Collections;
import java.util.Set;

public class VlsUserDetails extends User {
    private final Long userId;
    private final Long collegeId;
    private final Role baseRole;
    private final AccountStatus accountStatus;
    private final College.Status collegeStatus;
    private final Set<Long> coordinatorDepartmentIds;
    private final int tokenVersion;

    public VlsUserDetails(Long userId,
                          Long collegeId,
                          String email,
                          String password,
                          Role baseRole,
                          AccountStatus accountStatus,
                          College.Status collegeStatus,
                          Set<Long> coordinatorDepartmentIds,
                          Collection<? extends GrantedAuthority> authorities,
                          int tokenVersion,
                          boolean enabled) {
        super(email, password, enabled, true, true, true, authorities);
        this.userId = userId;
        this.collegeId = collegeId;
        this.baseRole = baseRole;
        this.accountStatus = accountStatus;
        this.collegeStatus = collegeStatus;
        this.coordinatorDepartmentIds = coordinatorDepartmentIds != null
            ? Collections.unmodifiableSet(coordinatorDepartmentIds)
            : Set.of();
        this.tokenVersion = tokenVersion;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getCollegeId() {
        return collegeId;
    }

    public Role getBaseRole() {
        return baseRole;
    }

    public AccountStatus getAccountStatus() {
        return accountStatus;
    }

    public College.Status getCollegeStatus() {
        return collegeStatus;
    }

    public Set<Long> getCoordinatorDepartmentIds() {
        return coordinatorDepartmentIds;
    }

    public int getTokenVersion() {
        return tokenVersion;
    }
}
