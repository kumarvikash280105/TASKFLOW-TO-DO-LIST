package com.taskflow.repository;

import com.taskflow.entity.Note;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NoteRepository extends JpaRepository<Note, Long> {

    @Modifying
    @Query("UPDATE Note n SET n.task = null WHERE n.task.id = :taskId")
    int detachTask(@Param("taskId") Long taskId);

    @Query("SELECT n FROM Note n LEFT JOIN FETCH n.task WHERE n.user.id = :userId "
         + "ORDER BY n.pinned DESC, n.updatedAt DESC")
    List<Note> findByUserIdOrdered(@Param("userId") Long userId);

    @Query("SELECT n FROM Note n LEFT JOIN FETCH n.task WHERE n.user.id = :userId "
         + "AND (LOWER(n.title) LIKE LOWER(CONCAT('%', :query, '%')) "
         + "OR LOWER(n.content) LIKE LOWER(CONCAT('%', :query, '%'))) "
         + "ORDER BY n.pinned DESC, n.updatedAt DESC")
    List<Note> searchByUserId(@Param("userId") Long userId, @Param("query") String query);

    Optional<Note> findByIdAndUserId(Long id, Long userId);
}
