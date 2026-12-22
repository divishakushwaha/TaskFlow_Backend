package com.taskflow;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TaskRepository extends JpaRepository<Task, Long> {

    List<Task> findByUserIdOrderByIdAsc(Long userId);

    Optional<Task> findByIdAndUserId(Long id, Long userId);

    @Query("""
            select t from Task t
            where t.userId = :userId
              and (lower(t.title) like lower(concat('%', :q, '%'))
                   or lower(coalesce(t.description, '')) like lower(concat('%', :q, '%')))
            order by t.id
            """)
    List<Task> searchByKeyword(@Param("userId") Long userId, @Param("q") String query);
}
