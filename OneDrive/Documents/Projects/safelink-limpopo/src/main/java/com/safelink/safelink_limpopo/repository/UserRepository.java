/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Interface.java to edit this template
 */
package com.safelink.safelink_limpopo.repository;

/**
 *
 * @author matha
 */

import com.safelink.safelink_limpopo.entity.Role;
import com.safelink.safelink_limpopo.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository

public interface UserRepository extends JpaRepository<User , Long> {
  
     Optional<User> findByUsername(String username);
    boolean existsByUsername(String username);
    boolean existsByEmail(String email);
    boolean existsByEmailIgnoreCase(String email);
    Optional<User> findFirstByEmailIgnoreCase(String email);

    // Admin page: all users, in name order
    List<User> findAllByOrderByUsernameAsc();

    // How many administrators can still log in (used to protect the last one)
    long countByRoleAndActiveTrue(Role role);

    // The people an incident can be assigned to
    List<User> findByRoleInAndActiveTrueOrderByUsernameAsc(Collection<Role> roles);
}
