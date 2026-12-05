package com.tuition.feetracker.student;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface StudentRepository extends JpaRepository<Student, Long> {

    /** Case-insensitive "name contains" search. An empty search matches everyone. */
    @Query("select s from Student s where lower(s.name) like lower(concat('%', :search, '%'))")
    Page<Student> search(@Param("search") String search, Pageable pageable);
}
