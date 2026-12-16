package com.example.Kuber.controller;

import com.example.Kuber.dto.LeaveReqStatusDTO;
import com.example.Kuber.dto.LeaveRequestDto;
import com.example.Kuber.model.LeaveRequest;
import com.example.Kuber.service.LeaveRequestService;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.data.domain.Page;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/leaveRequest")
public class LeaveRequestController {

private final LeaveRequestService leaveRequestService;

    public LeaveRequestController(LeaveRequestService leaveRequestService) {
        this.leaveRequestService = leaveRequestService;
    }

    //add request
    @PostMapping("/add")
    public ResponseEntity<String> add(@Valid @RequestBody LeaveRequest leaveRequest){
        return leaveRequestService.addRequest(leaveRequest);
    }
    //Fetch Requests
    @GetMapping("/getall")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'MANAGER')")
    public ResponseEntity<List<LeaveRequestDto>> get(@RequestParam (required = false) Integer page,
                                     @RequestParam (required = false) Integer size){

        List<LeaveRequestDto> dtolist = leaveRequestService.getall(page, size);
        return ResponseEntity.ok(dtolist);
    }
    // fetch by any value (search specification)
    @GetMapping("/search")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'MANAGER')")
    public Page<LeaveRequest> search(@RequestParam String value,
                                     @RequestParam (required = false) Integer page,
                                     @RequestParam (required = false) Integer size){
        return leaveRequestService.search(value, page, size);
    }
    
    //edit request
    @PutMapping("/edit/{id}")
    public Optional<ResponseEntity<String>> edit(@PathVariable Long id, @RequestBody LeaveRequest updatedLeaveRequest){
        return leaveRequestService.editRequest(id, updatedLeaveRequest);
        
    }
    //update status when leaveRequest approved or rejected
    @Transactional
    @PutMapping("/approveOrReject/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'HR', 'MANAGER')")
    public ResponseEntity<String> approveOrRejectLeave(@PathVariable Long id, @RequestBody LeaveReqStatusDTO dto) {
        if (dto.getLeaveRequestId() == null) {
            dto.setLeaveRequestId(id);
        } else if (!id.equals(dto.getLeaveRequestId())) {
            throw new IllegalArgumentException("Path leave request ID does not match request body.");
        }
        return leaveRequestService.approveOrRejectLeave(dto);
    }
    //delete request\
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<String> delete(@PathVariable Long id){
        return leaveRequestService.delete(id);
    }



}


