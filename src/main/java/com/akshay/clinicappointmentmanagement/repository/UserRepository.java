package com.akshay.clinicappointmentmanagement.repository;

import org.springframework.dao.DataAccessException;
import com.akshay.clinicappointmentmanagement.model.User;

public interface UserRepository {

    void save(User user) throws DataAccessException;
}
