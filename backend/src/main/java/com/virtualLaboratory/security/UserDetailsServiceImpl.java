package com.virtualLaboratory.security;

import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.User;
import com.virtualLaboratory.repository.CoordinatorAppointmentRepository;
import com.virtualLaboratory.repository.DeanAppointmentRepository;
import com.virtualLaboratory.repository.UserRepository;
import com.virtualLaboratory.services.EmailReservationService;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
public class UserDetailsServiceImpl implements UserDetailsService {
    private final UserRepository userRepository;
    private final DeanAppointmentRepository deanAppointmentRepository;
    private final CoordinatorAppointmentRepository coordinatorAppointmentRepository;

    public UserDetailsServiceImpl(UserRepository userRepository,
                                  DeanAppointmentRepository deanAppointmentRepository,
                                  CoordinatorAppointmentRepository coordinatorAppointmentRepository) {
        this.userRepository = userRepository;
        this.deanAppointmentRepository = deanAppointmentRepository;
        this.coordinatorAppointmentRepository = coordinatorAppointmentRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        String normalizedEmail = EmailReservationService.normalizeEmail(username);
        if (normalizedEmail == null || normalizedEmail.isEmpty()) {
            throw new UsernameNotFoundException("User not found");
        }
        User user = userRepository.findWithCollegeByEmailIgnoreCase(normalizedEmail)
            .orElseThrow(() -> new UsernameNotFoundException("User not found"));

        if (user.getAccountStatus() != User.AccountStatus.ACTIVE) {
            throw new DisabledException("Account is disabled");
        }

        College college = user.getCollege();
        College.Status collegeStatus = college != null ? college.getStatus() : null;
        if (user.getRole() != User.Role.GLOBAL_ADMIN) {
            if (college == null || college.getStatus() != College.Status.ACTIVE) {
                throw new DisabledException("College is suspended or unavailable");
            }
        }

        if (user.getRole() == User.Role.DEAN) {
            boolean hasActiveAppointment = deanAppointmentRepository
                .existsByCollegeIdAndUserIdAndActiveTrue(college.getId(), user.getId());
            if (!hasActiveAppointment) {
                throw new DisabledException("No active Dean appointment");
            }
        }

        List<GrantedAuthority> authorities = new ArrayList<>();
        if (user.getRole() != null) {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
        }

        Set<Long> coordinatorBatchIds = Set.of();
        if (user.getRole() == User.Role.TEACHER && college != null) {
            List<Long> activeBatchIds = coordinatorAppointmentRepository
                .findActiveBatchIdsByTeacherIdAndCollegeId(user.getId(), college.getId());
            if (!activeBatchIds.isEmpty()) {
                coordinatorBatchIds = new LinkedHashSet<>(activeBatchIds);
                authorities.add(new SimpleGrantedAuthority("ROLE_COORDINATOR"));
            }
        }

        return new VlsUserDetails(
            user.getId(),
            college != null ? college.getId() : null,
            user.getEmail(),
            user.getPassword(),
            user.getRole(),
            user.getAccountStatus(),
            collegeStatus,
            coordinatorBatchIds,
            authorities,
            user.currentTokenVersion(),
            true
        );
    }
}
