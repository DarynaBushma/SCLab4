package org.example.sclab4.controller;

import jakarta.validation.Valid;
import java.util.List;
import org.example.sclab4.dto.UpdateUserRoleRequest;
import org.example.sclab4.dto.UserDto;
import org.example.sclab4.security.AuthenticatedUser;
import org.example.sclab4.service.ExpenseService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class UserController {

    private final ExpenseService expenseService;

    public UserController(ExpenseService expenseService) {
        this.expenseService = expenseService;
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserDto>> getAllUsers(@AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(expenseService.getAllUsers(actor));
    }

    @GetMapping("/user/{userId}")
    public ResponseEntity<UserDto> getUserById(
            @PathVariable Long userId,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return ResponseEntity.ok(expenseService.getUserById(userId, actor));
    }

    @PatchMapping("/user/{userId}/role")
    public ResponseEntity<UserDto> updateUserRole(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateUserRoleRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        return ResponseEntity.ok(expenseService.updateUserRole(userId, request.role(), actor));
    }

    @DeleteMapping("/user/{userId}")
    public ResponseEntity<Void> deleteUser(
            @PathVariable Long userId,
            @AuthenticationPrincipal AuthenticatedUser actor
    ) {
        expenseService.deleteUser(userId, actor);
        return ResponseEntity.noContent().build();
    }
}
