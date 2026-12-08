package com.portfolio.ems.employee;

import org.springframework.data.domain.*;
import org.springframework.data.jpa.repository.*;
import java.util.List;
import java.util.Optional;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {
    @Override
    @EntityGraph(attributePaths = "department")
    Optional<Employee> findById(Long id);

    boolean existsByEmail(String email);
    Optional<Employee> findByEmail(String email);
    boolean existsByEmailAndIdNot(String email, long id);
    boolean existsByDepartmentId(long departmentId);

    @EntityGraph(attributePaths = "department")
    @Query("""
            select e from Employee e where (:department is null or e.department.id = :department)
              and ((:status is null and e.status <> com.portfolio.ems.employee.EmploymentStatus.ARCHIVED)
                   or e.status = :status)
              and (lower(concat(e.firstName, ' ', e.lastName)) like :pattern escape '!'
                   or lower(e.email) like :pattern escape '!'
                   or lower(e.employeeCode) like :pattern escape '!'
                   or lower(e.jobTitle) like :pattern escape '!')
            """)
    Page<Employee> search(Long department, EmploymentStatus status, String pattern, Pageable pageable);

    @EntityGraph(attributePaths = "department")
    List<Employee> findTop5ByStatusNotOrderByHireDateDescIdDesc(EmploymentStatus status);

    interface StatusCount {
        EmploymentStatus getStatus();
        long getTotal();
    }

    @Query("select e.status as status, count(e) as total from Employee e group by e.status")
    List<StatusCount> statusCounts();
}
