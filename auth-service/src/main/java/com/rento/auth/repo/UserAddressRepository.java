package com.rento.auth.repo;

import com.rento.auth.domain.UserAddress;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserAddressRepository extends JpaRepository<UserAddress, String> {
    List<UserAddress> findByUserId(String userId);
    Optional<UserAddress> findByIdAndUserId(String id, String userId);
}
