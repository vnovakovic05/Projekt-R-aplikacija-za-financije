package hr.osobnefinancije.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CategoryRepository extends JpaRepository<CategoryEntity, Integer> {

    Optional<CategoryEntity> findByIdAndUserId(Integer id, Integer userId);

    List<CategoryEntity> findAllByUserIdAndIdIn(Integer userId, Collection<Integer> ids);
}
