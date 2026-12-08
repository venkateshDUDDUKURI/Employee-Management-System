package com.portfolio.ems.auth;

import com.portfolio.ems.audit.AuditService;
import com.portfolio.ems.common.*;
import com.portfolio.ems.employee.*;
import com.portfolio.ems.security.*;
import java.time.Instant;
import java.util.Set;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.portfolio.ems.auth.AuthDtos.*;

@Service
public class AccountService {
    private final UserRepository users;
    private final EmployeeRepository employees;
    private final RefreshRepository refresh;
    private final AuditService audit;
    private final PasswordEncoder passwords;
    private final DatabaseLocks locks;

    public AccountService(UserRepository users, EmployeeRepository employees, RefreshRepository refresh,
                          AuditService audit, PasswordEncoder passwords, DatabaseLocks locks) {
        this.users = users;
        this.employees = employees;
        this.refresh = refresh;
        this.audit = audit;
        this.passwords = passwords;
        this.locks = locks;
    }

    public static boolean canAuthenticate(UserAccount user) {
        return user.enabled && (user.employee == null || user.employee.status != EmploymentStatus.ARCHIVED);
    }

    public static CurrentUser identity(UserAccount user) {
        return new CurrentUser(user.id, user.email, user.role, user.employee == null ? null : user.employee.id,
                user.mustChangePassword);
    }

    @Transactional(readOnly = true)
    public CurrentUser authenticate(long id, long tokenVersion) {
        UserAccount account = users.findById(id).filter(AccountService::canAuthenticate)
                .filter(user -> user.tokenVersion == tokenVersion).orElseThrow(ApiException::unauthorized);
        return identity(account);
    }

    @Transactional(readOnly = true)
    public Paging.Envelope<Account> list(int page, int size, String sort) {
        return Paging.map(users.findAll(Paging.request(page, size, sort, Set.of("id", "email", "role", "enabled"))),
                AccountService::view);
    }

    @Transactional(readOnly = true)
    public Account get(long id) {
        return view(require(id));
    }

    @Transactional
    public Account provision(long actor, Provision input) {
        locks.accountState();
        var account = create(input.email(), input.role(), input.employeeId(), input.temporaryPassword(), true);
        audit.record(actor, "USER_CREATED", "USER", account.id, "Provisioned an account.");
        return view(account);
    }

    @Transactional
    public void bootstrap(String email, String password) {
        locks.accountState();
        if (users.existsByRoleAndEnabledTrue(Role.ADMIN)) return;
        var account = create(email, Role.ADMIN, null, password, true);
        audit.record(null, "USER_CREATED", "USER", account.id, "Provisioned the initial administrator.");
    }

    private UserAccount create(String email, Role role, Long employeeId, String password, boolean temporary) {
        email = Inputs.verifiedEmail(email);
        PasswordPolicy.validate(password);
        if (users.existsByEmail(email)) throw ApiException.conflict("DUPLICATE_EMAIL", "That login email is already in use.");
        Employee employee = employeeId == null ? null :
                employees.findById(employeeId).orElseThrow(() -> ApiException.missing("Employee"));
        if (role == Role.EMPLOYEE && employee == null) throw ApiException.bad("Employee accounts require a linked employee.");
        if (employee != null && employee.status == EmploymentStatus.ARCHIVED) {
            throw ApiException.conflict("EMPLOYEE_ARCHIVED", "Reactivate the employee before provisioning login.");
        }
        if (employeeId != null && users.findByEmployeeId(employeeId).isPresent()) {
            throw ApiException.conflict("EMPLOYEE_LINKED", "This employee already has a login account.");
        }
        var user = new UserAccount();
        user.email = email;
        user.role = role;
        user.employee = employee;
        user.passwordHash = passwords.encode(password);
        user.mustChangePassword = temporary;
        user.enabled = true;
        return users.saveAndFlush(user);
    }

    @Transactional
    public void seed(String email, Role role, Long employeeId, String password) {
        locks.accountState();
        if (!users.existsByEmail(email)) create(email, role, employeeId, password, false);
    }

    @Transactional
    public Account change(long actor, long id, ChangeAccount input) {
        locks.accountState();
        var user = require(id);
        user.requireVersion(input.version());
        if (input.role() == Role.EMPLOYEE && user.employee == null) throw ApiException.bad("Employee accounts require a linked employee.");
        if (input.enabled() && user.employee != null && user.employee.status == EmploymentStatus.ARCHIVED) {
            throw ApiException.conflict("EMPLOYEE_ARCHIVED", "Reactivate the employee before enabling login.");
        }
        if (user.role == Role.ADMIN && (!input.enabled() || input.role() != Role.ADMIN)) protectLastAdmin(user);
        if (user.enabled != input.enabled() || user.role != input.role()) {
            user.enabled = input.enabled();
            user.role = input.role();
            invalidate(user);
            users.flush();
            audit.record(actor, "USER_UPDATED", "USER", id, "Updated account role or enabled state.");
        }
        return view(user);
    }

    @Transactional
    public void disableLinked(long actor, long employeeId) {
        locks.accountState();
        users.findByEmployeeId(employeeId).ifPresent(user -> {
            protectLastAdmin(user);
            user.enabled = false;
            invalidate(user);
            audit.record(actor, "USER_DISABLED", "USER", user.id, "Disabled login for an archived employee.");
        });
    }

    @Transactional
    public void reset(long actor, long id, Reset input) {
        locks.accountState();
        var user = require(id);
        user.requireVersion(input.version());
        setPassword(user, input.temporaryPassword(), true);
        audit.record(actor, "PASSWORD_RESET", "USER", id, "Set a temporary password.");
    }

    @Transactional
    public void changePassword(CurrentUser actor, ChangePassword input) {
        locks.accountState();
        var user = require(actor.id());
        if (!canAuthenticate(user)) throw ApiException.unauthorized();
        if (!PasswordPolicy.validLengthForBcrypt(input.currentPassword()) ||
                !passwords.matches(input.currentPassword(), user.passwordHash)) {
            throw ApiException.bad("The current password is incorrect.");
        }
        setPassword(user, input.newPassword(), false);
        audit.record(user.id, "PASSWORD_CHANGED", "USER", user.id, "Changed the account password.");
    }

    private UserAccount require(long id) {
        return users.findById(id).orElseThrow(() -> ApiException.missing("Account"));
    }

    private void protectLastAdmin(UserAccount user) {
        if (user.enabled && user.role == Role.ADMIN && users.countByRoleAndEnabledTrue(Role.ADMIN) <= 1) {
            throw ApiException.conflict("LAST_ADMIN", "Keep at least one enabled administrator.");
        }
    }

    private void setPassword(UserAccount user, String password, boolean temporary) {
        PasswordPolicy.validate(password);
        if (passwords.matches(password, user.passwordHash)) throw ApiException.bad("Choose a different password.");
        user.passwordHash = passwords.encode(password);
        user.mustChangePassword = temporary;
        invalidate(user);
    }

    private void invalidate(UserAccount user) {
        user.tokenVersion++;
        refresh.revokeUser(user.id, Instant.now());
    }

    private static Account view(UserAccount user) {
        return new Account(user.id, user.email, user.role, user.enabled,
                user.employee == null ? null : user.employee.id, user.mustChangePassword, user.version);
    }
}
