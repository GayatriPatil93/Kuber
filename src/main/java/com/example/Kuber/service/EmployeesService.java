package com.example.Kuber.service;

import com.example.Kuber.dto.EmployeesDTO;
import com.example.Kuber.events.EmployeeCreatedEvent;
import com.example.Kuber.exception.DepartmentNotFoundException;
import com.example.Kuber.exception.EmployeeNotFoundException;
import com.example.Kuber.model.Department;
import com.example.Kuber.model.Employees;
import com.example.Kuber.repository.DepartmentRepository;
import com.example.Kuber.repository.EmployeesRepository;
import com.example.Kuber.repository.LeaveTypesRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.stream.Collectors;


@Service
public class EmployeesService {

    private final EmployeesRepository employeeRepository;
    private final DepartmentRepository departmentRepository;
    private final LeaveTypesRepository leaveTypesRepository;
    private final ApplicationEventPublisher publisher;
    private final PasswordEncoder passwordEncoder;

    //Constructor Injection
    public EmployeesService(EmployeesRepository employeeRepository, DepartmentRepository departmentRepository, LeaveTypesRepository leaveTypesRepository, ApplicationEventPublisher publisher, PasswordEncoder passwordEncoder) {
        this.employeeRepository = employeeRepository;
        this.departmentRepository = departmentRepository;
        this.leaveTypesRepository = leaveTypesRepository;
        this.publisher = publisher;
        this.passwordEncoder = passwordEncoder;
    }

    //Add emp
    public Employees addEmployee(Employees employees){

        if (employees.getDepartment() == null || employees.getDepartment().getId() == null) {
            throw new IllegalArgumentException("A department is required.");
        }
        if (employees.getPassword() == null || employees.getPassword().isBlank()) {
            throw new IllegalArgumentException("A password is required.");
        }
        if (employees.getRe_enterpassword() != null && !employees.getPassword().equals(employees.getRe_enterpassword())) {
            throw new IllegalArgumentException("Password confirmation does not match.");
        }
        Department dept = departmentRepository.findById(employees.getDepartment().getId())
                .orElseThrow(()-> new DepartmentNotFoundException("Department Not Found"));
        employees.setDepartment(dept);
        employees.setPassword(passwordEncoder.encode(employees.getPassword()));
        dept.incrementEmp();
        departmentRepository.save(dept);
        Employees emp = employeeRepository.save(employees);

         //publish event here
        publisher.publishEvent(new EmployeeCreatedEvent(emp));
        return emp;


    }
    //Fetch All
    public Object getallEmployees(Integer page , Integer size){
        if (page != null && size != null) {
            Pageable pageable = PageRequest.of(page, size);
            return employeeRepository.findAll(pageable).stream()
                    .map(this::convertToDto)
                    .collect(Collectors.toList());
        }
        else {
            return employeeRepository.findAll();
        }
    }
    //Fetch By ID
    public Optional<Employees> getEmployeebyId(Long id){
        if(!employeeRepository.existsById(id)){
            throw new EmployeeNotFoundException("Employee Id does not exists.");
        }
        return employeeRepository.findById(id);
    }
    //Edit
    public ResponseEntity<String> editEmp(Long id, Employees updatedEmployee) {
        if(!employeeRepository.existsById(id)){
            throw new EmployeeNotFoundException("Employee does not exists.");
        }
        return employeeRepository.findById(id)
                .map(employee -> {
                    employee.setFirstName(updatedEmployee.getFirstName());
                    employee.setLastName(updatedEmployee.getLastName());
                    employee.setGender(updatedEmployee.getGender());
                    employee.setMobile(updatedEmployee.getMobile());
                    if (updatedEmployee.getPassword() != null && !updatedEmployee.getPassword().isBlank()) {
                        if (updatedEmployee.getRe_enterpassword() != null && !updatedEmployee.getPassword().equals(updatedEmployee.getRe_enterpassword())) {
                            throw new IllegalArgumentException("Password confirmation does not match.");
                        }
                        employee.setPassword(passwordEncoder.encode(updatedEmployee.getPassword()));
                    }
                    employee.setDesignation(updatedEmployee.getDesignation());
                    if (updatedEmployee.getDepartment() == null || updatedEmployee.getDepartment().getId() == null) {
                        throw new IllegalArgumentException("A department is required.");
                    }
                    Department newDepartment = departmentRepository.findById(updatedEmployee.getDepartment().getId())
                            .orElseThrow(() -> new DepartmentNotFoundException("Department not found."));
                    if (!newDepartment.getId().equals(employee.getDepartment().getId())) {
                        Department previousDepartment = employee.getDepartment();
                        previousDepartment.setTotalEmployees(Math.max(0L, (previousDepartment.getTotalEmployees() == null ? 0L : previousDepartment.getTotalEmployees()) - 1));
                        newDepartment.setTotalEmployees((newDepartment.getTotalEmployees() == null ? 0L : newDepartment.getTotalEmployees()) + 1);
                        departmentRepository.save(previousDepartment);
                        departmentRepository.save(newDepartment);
                    }
                    employee.setDepartment(newDepartment);
                    employee.setAddress(updatedEmployee.getAddress());
                    employee.setEmail(updatedEmployee.getEmail());
                    employee.setDateOfBirth(updatedEmployee.getDateOfBirth());
                    employee.setEducation(updatedEmployee.getEducation());
                    employee.setImage(updatedEmployee.getImage());
                    employee.setSalary(updatedEmployee.getSalary());
                    employee.setActive(updatedEmployee.isActive());

                    employeeRepository.save(employee);
                    return ResponseEntity.ok("Employee Details Updated Successfully");
                })
                .orElse(ResponseEntity.notFound().build());
    }
    //Delete Employee
    public ResponseEntity<String> deleteEmp(Long id) {
        Employees emp = employeeRepository.findById(id).orElseThrow(()->
                new EmployeeNotFoundException("Employee not found.")) ;
        Department dept = emp.getDepartment();
        dept.setTotalEmployees(dept.getTotalEmployees() -1);
        departmentRepository.save(dept);
        return employeeRepository.findById(id)
                .map(employee -> {
                    employeeRepository.delete(employee);
                    return ResponseEntity.ok("Employee Deleted Successfully");
                }).orElse(ResponseEntity.notFound().build());
    }

    //specification for search

    public Page<Employees> searchByAnyField(String value, Integer page, Integer size) {

        Specification<Employees> specification = (root, query, cb) -> {
            if (value == null || value.trim().isEmpty()) {
                return cb.conjunction();

            }
            String pattern = "%" + value.toLowerCase() + "%";
            Predicate firstName = cb.like(cb.lower(root.get("firstName")), pattern);
            Predicate lastName = cb.like(cb.lower(root.get("lastName")), pattern);
            Predicate gender = cb.like(cb.lower(root.get("gender")), pattern);
            Predicate mobile = cb.like(cb.lower(root.get("mobile")), pattern);
            Predicate designation = cb.like(cb.lower(root.get("designation")), pattern);
            Predicate department = cb.like(cb.lower(root.join("department").get("name")), pattern);
            Predicate address = cb.like(cb.lower(root.get("address")), pattern);
            Predicate email = cb.like(cb.lower(root.get("email")), pattern);
            Predicate education = cb.like(cb.lower(root.get("education")), pattern);
            Predicate dateOfBirth = cb.like(root.get("dateOfBirth").as(String.class), "%" + value + "%");
            Predicate salary = cb.like(root.get("salary").as(String.class), "%" + value + "%");

            return cb.or(firstName, lastName, gender, mobile, designation, department, address, email, dateOfBirth, education, salary);
        };
        if ((page != null) && (size != null)) {
            Pageable pageable = PageRequest.of(page, size);
            return employeeRepository.findAll(specification,pageable);
        }
        return employeeRepository.findAll(specification,PageRequest.of(0,100));
    }


    public EmployeesDTO convertToDto(Employees employees){
        EmployeesDTO dto = new EmployeesDTO();
        dto.setName(employees.getFirstName()+ " "+employees.getLastName());
        dto.setGender(employees.getGender());
        dto.setDesignation(employees.getDesignation());
        dto.setEducation(employees.getEducation());
        dto.setEmail(employees.getEmail());
        dto.setDateOfBirth(employees.getDateOfBirth());
        dto.setMobile(employees.getMobile());
        dto.setSalary(employees.getSalary());
        dto.setImage(employees.getImage());

        if(employees.getDepartment()!= null){
            dto.setDepartmentname(employees.getDepartment().getName());
        }

        return dto;
    }

}

