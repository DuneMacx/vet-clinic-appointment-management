package com.akshay.clinicappointmentmanagement.mapper;

import org.mapstruct.Mapper;
import com.akshay.clinicappointmentmanagement.rest.dto.SpecialtyDto;
import com.akshay.clinicappointmentmanagement.model.Specialty;

import java.util.Collection;

/**
 * Map Specialty & SpecialtyDto using mapstruct
 */
@Mapper
public interface SpecialtyMapper {
    Specialty toSpecialty(SpecialtyDto specialtyDto);

    SpecialtyDto toSpecialtyDto(Specialty specialty);

    Collection<SpecialtyDto> toSpecialtyDtos(Collection<Specialty> specialties);

    Collection<Specialty> toSpecialtys(Collection<SpecialtyDto> specialties);

}
