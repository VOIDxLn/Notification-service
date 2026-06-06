package com.vivaeventos.notification.dto;

import com.vivaeventos.notification.entity.NotificationLog;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface NotificationMapper {

    NotificationLogResponse toResponse(NotificationLog log);
}
