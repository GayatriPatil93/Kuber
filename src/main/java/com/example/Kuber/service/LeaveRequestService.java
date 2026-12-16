package com.example.Kuber.service;

import com.example.Kuber.dto.LeaveReqStatusDTO;
import com.example.Kuber.dto.LeaveRequestDto;
import com.example.Kuber.exception.ConstraintException;
import com.example.Kuber.exception.LeaveRequestAlreadyExistsException;
import com.example.Kuber.exception.LeaveRequestAlreadyProcessedException;
import com.example.Kuber.model.*;
import com.example.Kuber.repository.EmployeesRepository;
import com.example.Kuber.repository.LeaveBalanceRepository;
import com.example.Kuber.repository.LeaveRequestRepository;
import com.example.Kuber.repository.LeaveTypesRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Field;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class LeaveRequestService {

    private final EmployeesRepository employeesRepository;
    private final LeaveTypesRepository leaveTypesRepository;
    private final LeaveRequestRepository leaveRequestRepository;
    private final LeaveBalanceRepository leaveBalanceRepository;

    public LeaveRequestService(EmployeesRepository employeesRepository, LeaveTypesRepository leaveTypesRepository, LeaveRequestRepository leaveRequestRepository, LeaveBalanceRepository leaveBalanceRepository) {
        this.employeesRepository = employeesRepository;
        this.leaveTypesRepository = leaveTypesRepository;
        this.leaveRequestRepository = leaveRequestRepository;
        this.leaveBalanceRepository = leaveBalanceRepository;
    }

    public ResponseEntity<String> addRequest(LeaveRequest leaveRequest) {

        if (leaveRequest.getEmployees() == null || leaveRequest.getEmployees().getId() == null
                || leaveRequest.getLeaveTypes() == null || leaveRequest.getLeaveTypes().getId() == null) {
            throw new IllegalArgumentException("Employee and leave type are required.");
        }
        if (leaveRequest.getLeaveFrom() == null || leaveRequest.getLeaveTo() == null
                || leaveRequest.getLeaveTo().isBefore(leaveRequest.getLeaveFrom())) {
            throw new IllegalArgumentException("A valid leave date range is required.");
        }
        Employees emp = employeesRepository.findById(leaveRequest.getEmployees().getId()).orElseThrow(() -> new ConstraintException("Employee not found."));
        requireEmployeeAccess(emp);
        // check if already leave request for same from and todate
        // if found then not allowed to create leave request
        LeaveTypes type = leaveTypesRepository.findById(leaveRequest.getLeaveTypes().getId()).orElseThrow(() -> new ConstraintException("Leave type not found."));

        boolean exists = leaveRequestRepository.existsByEmployeesAndLeaveFromAndLeaveTo(emp, leaveRequest.getLeaveFrom(), leaveRequest.getLeaveTo());
        if (exists) {
            throw new LeaveRequestAlreadyExistsException("Leave already exists for this dates.");
        }

        leaveRequest.setEmployees(emp);
        leaveRequest.setLeaveTypes(type);
        leaveRequest.setNoOfDays(Math.toIntExact(ChronoUnit.DAYS.between(leaveRequest.getLeaveFrom(), leaveRequest.getLeaveTo()) + 1));
        leaveRequest.setRequestedOn(LocalDate.now());
        leaveRequest.setStatus(LeaveStatus.PENDING);


        leaveRequestRepository.save(leaveRequest);
        return ResponseEntity.ok("Request Created Successfully.");
    }

    //fetch all
    private LeaveRequestDto convertTodto(LeaveRequest request) {
        LeaveRequestDto dto = new LeaveRequestDto();
        dto.setId(request.getId());

        if (request.getEmployees() != null) {
            dto.setEmpid(request.getEmployees().getId());
            dto.setEmpname(request.getEmployees().getFirstName() + " " + request.getEmployees().getLastName());
        }

        if (request.getLeaveTypes() != null) {
            dto.setLeaveTypeId(request.getLeaveTypes().getId());
            dto.setLeaveTypeName(request.getLeaveTypes().getLeavename());
        }
        if (request.getEmployees().getDepartment() != null) {
            dto.setDepartment(request.getEmployees().getDepartment().getName());

        }
        dto.setLeaveFrom(request.getLeaveFrom());
        dto.setLeaveTo(request.getLeaveTo());
        dto.setDurationType(request.getDurationType());
        dto.setStatus(LeaveStatus.valueOf(String.valueOf(request.getStatus())));
        dto.setDurationType(request.getDurationType());
        dto.setRequestedOn(LocalDate.now());
        dto.setReason(request.getReason());
        dto.setNote(request.getNote());
        dto.setApprovalDate(request.getApprovalDate());
        dto.setNoOfDays(request.getNoOfDays());
        return dto;
    }

    public List<LeaveRequestDto> getall(Integer page, Integer size) {
        List<LeaveRequest> leaveRequests;

        if (page != null && size != null) {
            Pageable pageable = PageRequest.of(page, size);
            leaveRequests = leaveRequestRepository.findAll(pageable).getContent();
        } else {
            leaveRequests = leaveRequestRepository.findAll();
        }

        List<LeaveRequestDto> dtoList = new ArrayList<>();
        for (LeaveRequest request : leaveRequests) {
            dtoList.add(convertTodto(request));
        }

        return dtoList;
    }


    public Optional<ResponseEntity<String>> editRequest(Long id, LeaveRequest updatedLeaveRequest) {
        return leaveRequestRepository.findById(id)
                .map(leaveRequest -> {
                    requireEmployeeAccess(leaveRequest.getEmployees());
                    if (isEmployee()) {
                        if (leaveRequest.getStatus() != LeaveStatus.PENDING) {
                            throw new IllegalArgumentException("Only pending leave requests can be edited.");
                        }
                        if (updatedLeaveRequest.getEmployees() != null
                                && !leaveRequest.getEmployees().getId().equals(updatedLeaveRequest.getEmployees().getId())) {
                            throw new IllegalArgumentException("Employees cannot transfer a leave request to another employee.");
                        }
                    }
                    if (updatedLeaveRequest.getEmployees() != null) {
                        leaveRequest.setEmployees(updatedLeaveRequest.getEmployees());
                    }
                    leaveRequest.setLeaveFrom(updatedLeaveRequest.getLeaveFrom());
                    leaveRequest.setLeaveTo(updatedLeaveRequest.getLeaveTo());
                    leaveRequest.setLeaveTypes(updatedLeaveRequest.getLeaveTypes());
                    leaveRequest.setNoOfDays(updatedLeaveRequest.getNoOfDays());
                    leaveRequest.setRequestedOn(updatedLeaveRequest.getRequestedOn());
                    leaveRequest.setNote(updatedLeaveRequest.getNote());
                    if (!isEmployee()) {
                        leaveRequest.setApprovalDate(updatedLeaveRequest.getApprovalDate());
                        leaveRequest.setStatus(updatedLeaveRequest.getStatus());
                    }
                    leaveRequest.setDurationType(updatedLeaveRequest.getDurationType());
                    leaveRequest.setReason(updatedLeaveRequest.getReason());
                    leaveRequestRepository.save(leaveRequest);
                    return ResponseEntity.ok("Request Updated.");
                });
    }

    public ResponseEntity<String> delete(Long id) {
        return leaveRequestRepository.findById(id)
                .map(leaveRequest -> {
                    requireEmployeeAccess(leaveRequest.getEmployees());
                    if (isEmployee() && leaveRequest.getStatus() != LeaveStatus.PENDING) {
                        throw new IllegalArgumentException("Only pending leave requests can be deleted.");
                    }
                    leaveRequestRepository.delete(leaveRequest);
                    return ResponseEntity.ok("Request Deleted...");
                }).orElse(ResponseEntity.notFound().build());
    }

    //specification logic
    public Page<LeaveRequest> search(String value, Integer page, Integer size) {
        Pageable pageable = PageRequest.of(
                page != null ? page : 0,
                size != null ? size : 10
        );

        return leaveRequestRepository.findAll((root, query, cb) -> {
            if (value == null || value.trim().isEmpty()) {
                return cb.conjunction(); // returns all records
            }

            String lowerValue = "%" + value.toLowerCase() + "%";
            Predicate predicate = cb.disjunction();

            for (Field field : LeaveRequest.class.getDeclaredFields()) {
                if (field.getType().equals(String.class)) {
                    predicate = cb.or(predicate,
                            cb.like(cb.lower(root.get(field.getName())), lowerValue));
                }
            }
            predicate = cb.or(predicate,
                    cb.like(root.get("leaveFrom").as(String.class), "%" + value + "%"),
                    cb.like(root.get("leaveTo").as(String.class), "%" + value + "%"),
                    cb.like(root.get("requestedOn").as(String.class), "%" + value + "%"),
                    cb.like(root.get("approvalDate").as(String.class), "%" + value + "%")
            );

            return predicate;
        }, pageable);
    }


    public ResponseEntity<String> approveOrRejectLeave(LeaveReqStatusDTO dto) {
        if (dto.getLeaveRequestId() == null || dto.getStatus() == null) {
            throw new IllegalArgumentException("Leave request ID and status are required.");
        }
        LeaveRequest request = leaveRequestRepository.findById(dto.getLeaveRequestId()).orElseThrow(()->
                new ConstraintException("Leave Request Not Found"));

        String currentStatus = request.getStatus() != null ? request.getStatus().toString().toUpperCase() : "PENDING";
        if (currentStatus.equals("APPROVED") || currentStatus.equals("REJECTED")) {
            throw new LeaveRequestAlreadyProcessedException(
                    "This request already " + request.getStatus().toString().toLowerCase() + ". So, it cannot be modified.");
        }

        if (LocalDate.now().isAfter(request.getLeaveTo())) {
            throw new LeaveRequestAlreadyProcessedException(
                    "Cannot modified request after its end date."
            );
        }
        request.setStatus(dto.getStatus());
        request.setApprovedBy(dto.getApprovedBy());
        request.setApprovalDate(LocalDate.now());
        leaveRequestRepository.save(request);

        Employees employees = request.getEmployees();
        LeaveTypes leaveTypes = request.getLeaveTypes();
        LeaveBalance leaveBalance = leaveBalanceRepository.findByEmployeesAndLeaveTypes(employees, leaveTypes);
        if (leaveBalance == null) {
            throw new ConstraintException("Leave balance not found for this employee and leave type.");
        }

        long requestedDays = request.getNoOfDays() == null ? 0L : request.getNoOfDays();

        if (dto.getStatus().equals(LeaveStatus.APPROVED)) {
            long currentBalance = leaveBalance.getCurrentBalance() == null ? 0L : leaveBalance.getCurrentBalance();
            if (requestedDays <= 0 || currentBalance < requestedDays) {
                throw new ConstraintException("Insufficient leave balance for this request.");
            }
            leaveBalance.setAcceptedLeave((leaveBalance.getAcceptedLeave() == null ? 0L : leaveBalance.getAcceptedLeave()) + requestedDays);
            leaveBalance.setUsedLeave((leaveBalance.getUsedLeave() == null ? 0L : leaveBalance.getUsedLeave()) + requestedDays);
            leaveBalance.setCurrentBalance(currentBalance - requestedDays);
            leaveBalance.setTotalBalance((leaveBalance.getTotalBalance() == null ? currentBalance : leaveBalance.getTotalBalance()) - requestedDays);

        } else if (dto.getStatus().equals(LeaveStatus.REJECTED)) {
            leaveBalance.setRejectedLeave((leaveBalance.getRejectedLeave() == null ? 0L : leaveBalance.getRejectedLeave()) + requestedDays);

        }
        leaveBalanceRepository.save(leaveBalance);
        return ResponseEntity.ok("Leave " + dto.getStatus() + " Successfully..!");

    }

    private void requireEmployeeAccess(Employees employee) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new IllegalArgumentException("Authentication is required.");
        }
        if (isEmployee() && !authentication.getName().equalsIgnoreCase(employee.getEmail())) {
            throw new IllegalArgumentException("You can only manage your own leave requests.");
        }
    }

    private boolean isEmployee() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ROLE_EMPLOYEE"::equals);
    }
}
