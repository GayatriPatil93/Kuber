package com.example.Kuber.security;

import com.example.Kuber.model.Employees;
import com.example.Kuber.model.Role;
import com.example.Kuber.repository.EmployeesRepository;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class EmployeeUserDetailsService implements UserDetailsService {
    private final EmployeesRepository employeesRepository;

    public EmployeeUserDetailsService(EmployeesRepository employeesRepository) {
        this.employeesRepository = employeesRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        Employees employee = employeesRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UsernameNotFoundException("Invalid email or password."));
        Role role = employee.getRole() == null ? Role.EMPLOYEE : employee.getRole();
        return User.withUsername(employee.getEmail())
                .password(employee.getPassword())
                .authorities(List.of(new SimpleGrantedAuthority("ROLE_" + role.name())))
                .disabled(!employee.isActive())
                .build();
    }
}
