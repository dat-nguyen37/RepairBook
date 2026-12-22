package com.repairbook.auth.api;

import com.repairbook.auth.api.dto.UserResponse;
import com.repairbook.auth.domain.User;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface AuthMapper {

    UserResponse toUserResponse(User user);
}

