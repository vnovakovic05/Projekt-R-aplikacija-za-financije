package hr.osobnefinancije.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UserRepository extends JpaRepository<UserEntity, Integer> {

    @Query("select user from UserEntity user where lower(trim(user.email)) = lower(trim(:email))")
    Optional<UserEntity> findByNormalizedEmail(@Param("email") String email);
}
