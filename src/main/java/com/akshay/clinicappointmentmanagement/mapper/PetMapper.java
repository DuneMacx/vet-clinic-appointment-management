package com.akshay.clinicappointmentmanagement.mapper;

import org.jspecify.annotations.NonNull;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.data.domain.Page;
import com.akshay.clinicappointmentmanagement.model.Pet;
import com.akshay.clinicappointmentmanagement.model.PetType;
import com.akshay.clinicappointmentmanagement.rest.dto.PetDto;
import com.akshay.clinicappointmentmanagement.rest.dto.PetFieldsDto;
import com.akshay.clinicappointmentmanagement.rest.dto.PetPageDto;
import com.akshay.clinicappointmentmanagement.rest.dto.PetTypeDto;

import java.util.Collection;

/**
 * Map Pet & PetDto using mapstruct
 */
@Mapper(uses = VisitMapper.class)
public interface PetMapper {

    @Mapping(source = "owner.id", target = "ownerId")
    PetDto toPetDto(Pet pet);

    Collection<PetDto> toPetsDto(Collection<Pet> pets);

    Collection<Pet> toPets(Collection<PetDto> pets);

    @Mapping(source = "ownerId", target = "owner.id")
    Pet toPet(PetDto petDto);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "owner", ignore = true)
    @Mapping(target = "visits", ignore = true)
    Pet toPet(PetFieldsDto petFieldsDto);

    PetTypeDto toPetTypeDto(PetType petType);

    PetType toPetType(PetTypeDto petTypeDto);

    Collection<PetTypeDto> toPetTypeDtos(Collection<PetType> petTypes);

    default PetPageDto toPetPageDto(@NonNull Page<Pet> petPage) {
        PetPageDto petPageDto = new PetPageDto();
        petPageDto.setContent(toPetsDto(petPage.getContent()).stream().toList());
        petPageDto.setPage(petPage.getNumber());
        petPageDto.setSize(petPage.getSize());
        petPageDto.setTotalElements(petPage.getTotalElements());
        petPageDto.setTotalPages(petPage.getTotalPages());
        return petPageDto;
    }
}
