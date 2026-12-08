package com.portfolio.ems.config;

import com.portfolio.ems.auth.*;
import com.portfolio.ems.common.*;
import com.portfolio.ems.department.DepartmentService;
import com.portfolio.ems.employee.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import static com.portfolio.ems.employee.EmploymentStatus.*;

@Service
public class DemoSeed {
    private final DepartmentService departments;
    private final EmployeeService employees;
    private final EmployeeRepository employeeRepository;
    private final AccountService accounts;
    private final DatabaseLocks locks;

    public DemoSeed(DepartmentService departments, EmployeeService employees, EmployeeRepository employeeRepository,
                    AccountService accounts, DatabaseLocks locks) {
        this.departments = departments;
        this.employees = employees;
        this.employeeRepository = employeeRepository;
        this.accounts = accounts;
        this.locks = locks;
    }

    @Transactional
    public void seed(String admin, String hr, String employee) {
        if (locks.demoAlreadySeeded()) return;
        var descriptions = Map.of("Engineering", "Product development and technical infrastructure.",
                "HR", "People operations, recruiting and employee support.",
                "Finance", "Planning, accounting and reporting.",
                "Operations", "Business operations and internal services.");
        String[] names = {"Engineering", "HR", "Finance", "Operations"};
        String[] titles = {"Software Engineer", "People Specialist", "Financial Analyst", "Operations Coordinator"};
        String[] first = {"Asha", "Vihaan", "Meera", "Arjun", "Diya", "Ishaan", "Anaya", "Rohan", "Kavya", "Neel",
                "Tara", "Kabir", "Nisha", "Dev", "Ira", "Aarav", "Sara", "Aditya", "Riya", "Kiran"};
        String[] last = {"Sharma", "Rao", "Patel", "Das", "Nair", "Iyer", "Gupta", "Shah", "Singh", "Menon"};
        var departmentIds = new ArrayList<Long>();
        for (String name : names) {
            long id = departments.list().stream().filter(d -> d.name().equals(name))
                    .findFirst().orElseGet(() -> departments.create(null, new DepartmentService.Create(name, descriptions.get(name)))).id();
            departmentIds.add(id);
        }
        for (int index = 0; index < first.length; index++) {
            String address = first[index].toLowerCase(Locale.ROOT) + ".demo@example.test";
            if (!employeeRepository.existsByEmail(address)) {
                employees.create(null, new EmployeeDtos.Create(first[index], last[index % last.length], address, null,
                        titles[index % titles.length], departmentIds.get(index % titles.length),
                        LocalDate.of(2024, 1, 1).plusMonths(index), BigDecimal.valueOf(600000L + 21000L * index),
                        index % 7 == 6 ? INACTIVE : ACTIVE));
            }
        }
        var linked = employeeRepository.findByEmail("asha.demo@example.test")
                .orElseThrow(() -> ApiException.missing("Demo employee"));
        accounts.seed("admin@example.test", Role.ADMIN, null, admin);
        accounts.seed("hr@example.test", Role.HR, null, hr);
        accounts.seed("employee@example.test", Role.EMPLOYEE, linked.id, employee);
        locks.markDemoSeeded();
    }
}
