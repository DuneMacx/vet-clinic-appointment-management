package com.akshay.clinicappointmentmanagement.rest.controller.v2;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import com.akshay.clinicappointmentmanagement.mapper.PetMapper;
import com.akshay.clinicappointmentmanagement.model.Pet;
import com.akshay.clinicappointmentmanagement.rest.api.PetV2Api;
import com.akshay.clinicappointmentmanagement.rest.dto.PetPageDto;
import com.akshay.clinicappointmentmanagement.service.ClinicService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestMapping;

@RestController
@CrossOrigin(exposedHeaders = "errors, content-type")
@RequestMapping("/api")
public class PetRestControllerV2 implements PetV2Api {

    private final ClinicService clinicService;
    private final PetMapper petMapper;

    public PetRestControllerV2(ClinicService clinicService, PetMapper petMapper) {
        this.clinicService = clinicService;
        this.petMapper = petMapper;
    }

    @Override
    @PreAuthorize("hasRole(@roles.OWNER_ADMIN)")
    public ResponseEntity<PetPageDto> listPetsPage(Integer page, Integer size) {
        int pageNumber = page == null ? 0 : page;
        int pageSize = size == null ? 20 : size;
        Page<Pet> pets = this.clinicService.findPets(
            PageRequest.of(pageNumber, pageSize, Sort.by("id")));
        return new ResponseEntity<>(petMapper.toPetPageDto(pets), HttpStatus.OK);
    }

}
