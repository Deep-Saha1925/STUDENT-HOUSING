package com.deep.studenthousing.repository;

import com.deep.studenthousing.entity.Role;
import com.deep.studenthousing.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    // Case-insensitive, so existing accounts saved as "Name@Mail.com" still match "name@mail.com".
    @Query("SELECT u FROM User u WHERE LOWER(u.email) = LOWER(:email)")
    User findByEmail(@Param("email") String email);

    long countByRole(Role role);

    Optional<User> findFirstByRole(Role role);

    List<User> findByRoleOrderByFullNameAsc(Role role);

    /** Row lock held until the transaction ends, so one user's parallel requests are counted one at a time. */
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select u from User u where u.id = :id")
    java.util.Optional<User> lockById(@org.springframework.data.repository.query.Param("id") Long id);
}
