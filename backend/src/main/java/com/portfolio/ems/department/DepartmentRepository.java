package com.portfolio.ems.department;

import org.springframework.data.jpa.repository.*;
import java.util.List;

public interface DepartmentRepository extends JpaRepository<Department, Long> {
    List<Department> findAllByOrderByNameAscIdAsc();
    boolean existsByName(String name);
    boolean existsByNameAndIdNot(String name, long id);

    interface DepartmentCount {
        long getId();
        String getName();
        long getEmployeeCount();
    }

    @Query(value = """
            select d.id, d.name, count(e.id) as employeeCount from departments d
            left join employees e on e.department_id = d.id and e.status <> 'ARCHIVED'
            group by d.id, d.name order by d.name, d.id
            """, nativeQuery = true)
    List<DepartmentCount> employeeCounts();
}
