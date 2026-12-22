package com.attendance.management.controller;

import com.attendance.management.dto.CreateSupplyRequestRequest;
import com.attendance.management.dto.SupplyRequestDto;
import com.attendance.management.security.WorkspaceAccessContext;
import com.attendance.management.service.SupplyRequestService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** HO Supplies request list and creation API. */
@RestController
@RequestMapping("/api/supply-requests")
@Validated
public class SupplyRequestController {

    private final SupplyRequestService service;

    public SupplyRequestController(SupplyRequestService service) {
        this.service = service;
    }

    @GetMapping
    public List<SupplyRequestDto> list(
            @RequestParam(required = false) @Size(max = 160) String search) {
        return service.list(search);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SupplyRequestDto create(@Valid @RequestBody CreateSupplyRequestRequest request) {
        return service.create(request, WorkspaceAccessContext.current().username());
    }
}
