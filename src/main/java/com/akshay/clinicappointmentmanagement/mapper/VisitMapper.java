package com.akshay.clinicappointmentmanagement.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import com.akshay.clinicappointmentmanagement.model.Visit;
import com.akshay.clinicappointmentmanagement.rest.dto.VisitDto;
import com.akshay.clinicappointmentmanagement.rest.dto.VisitFieldsDto;

import java.util.Collection;

/**
 * Map Visit & VisitDto using mapstruct
 */
@Mapper(uses = PetMapper.class)
public interface VisitMapper {
    @Mapping(source = "petId", target = "pet.id")
    Visit toVisit(VisitDto visitDto);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "pet", ignore = true)
    Visit toVisit(VisitFieldsDto visitFieldsDto);

    @Mapping(source = "pet.id", target = "petId")
    VisitDto toVisitDto(Visit visit);

    Collection<VisitDto> toVisitsDto(Collection<Visit> visits);

}
