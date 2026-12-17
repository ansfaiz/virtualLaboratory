package com.virtualLaboratory.mapper;

import com.virtualLaboratory.dto.user.UserDTO;
import com.virtualLaboratory.entities.College;
import com.virtualLaboratory.entities.User;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class UserMapper {

    public UserDTO toDto(User user, Long batchId) {
        College college = user.getCollege();
        return new UserDTO(
            user.getId(),
            user.getFullName(),
            user.getEmail(),
            user.getRole() != null ? user.getRole().name() : null,
            user.getAccountStatus() != null ? user.getAccountStatus().name() : null,
            user.isActiveAccount(),
            college != null ? college.getId() : null,
            college != null ? college.getName() : null,
            batchId,
            List.of()
        );
    }
}
