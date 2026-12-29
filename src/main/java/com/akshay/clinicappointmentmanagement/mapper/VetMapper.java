package com.akshay.clinicappointmentmanagement.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import com.akshay.clinicappointmentmanagement.model.Vet;
import com.akshay.clinicappointmentmanagement.rest.dto.VetDto;
import com.akshay.clinicappointmentmanagement.rest.dto.VetFieldsDto;

import java.util.Collection;

/**
 * Map Vet & VetoDto using mapstruct
 */
@Mapper(uses = SpecialtyMapper.class)
public interface VetMapper {
    Vet toVet(VetDto vetDto);

    @Mapping(target = "id", ignore = true)
    Vet toVet(VetFieldsDto vetFieldsDto);

    VetDto toVetDto(Vet vet);

    Collection<VetDto> toVetDtos(Collection<Vet> vets);
}
