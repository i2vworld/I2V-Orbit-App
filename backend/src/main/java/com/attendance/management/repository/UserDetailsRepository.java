package com.attendance.management.repository;

import com.attendance.management.entity.UserDetails;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface UserDetailsRepository extends JpaRepository<UserDetails, String> {

    List<UserDetails> findByUserNameIn(Collection<String> userNames);
}
