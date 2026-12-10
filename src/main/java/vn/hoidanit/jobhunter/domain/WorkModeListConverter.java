package vn.hoidanit.jobhunter.domain;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

import jakarta.persistence.AttributeConverter;
import jakarta.persistence.Converter;
import vn.hoidanit.jobhunter.util.constant.WorkModeEnum;

/** Stores a short list of work modes as "ONSITE,HYBRID"; an empty list is stored as null (any mode). */
@Converter
public class WorkModeListConverter implements AttributeConverter<List<WorkModeEnum>, String> {

    @Override
    public String convertToDatabaseColumn(List<WorkModeEnum> modes) {
        return modes == null || modes.isEmpty() ? null
                : modes.stream().distinct().map(Enum::name).collect(Collectors.joining(","));
    }

    @Override
    public List<WorkModeEnum> convertToEntityAttribute(String value) {
        return value == null || value.isBlank() ? List.of()
                : Arrays.stream(value.split(",")).map(String::trim).map(WorkModeEnum::valueOf).toList();
    }
}
