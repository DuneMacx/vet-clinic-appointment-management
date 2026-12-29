package com.akshay.clinicappointmentmanagement.repository.springdatajpa;

import org.springframework.context.annotation.Profile;
import org.springframework.data.repository.Repository;
import com.akshay.clinicappointmentmanagement.model.User;
import com.akshay.clinicappointmentmanagement.repository.UserRepository;

@Profile("spring-data-jpa")
public interface SpringDataUserRepository extends UserRepository, Repository<User, String>  {

}
