package com.deep.studenthousing.controller;

import com.deep.studenthousing.entity.Property;
import com.deep.studenthousing.entity.Role;
import com.deep.studenthousing.entity.User;
import com.deep.studenthousing.service.ComplaintService;
import com.deep.studenthousing.service.PropertyService;
import com.deep.studenthousing.service.ReportService;
import com.deep.studenthousing.service.UserService;
import com.deep.studenthousing.util.InputRules;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Optional;

@Controller
@RequestMapping("/admin")
public class AdminController {

    private final UserService userService;
    private final PropertyService propertyService;
    private final ReportService reportService;
    private final ComplaintService complaintService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    public AdminController(UserService userService, PropertyService propertyService, ReportService reportService, ComplaintService complaintService) {
        this.userService = userService;
        this.propertyService = propertyService;
        this.reportService = reportService;
        this.complaintService = complaintService;
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model, Authentication authentication) {
        String email = authentication.getName();
        User admin = userService.findByEmail(email);

        model.addAttribute("admin", admin);
        model.addAttribute("unreadReports", reportService.countAdminUnread());
        model.addAttribute("unreadComplaints", complaintService.countAdminUnread());

        return "admin-dashboard";
    }

    // Users Page
    @GetMapping("/users")
    public String manageUsers(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size,
            Model model) {

        page = Math.max(page, 0);
        size = Math.min(Math.max(size, 1), 50);   // ?size=100000 must not load the whole table
        Page<User> userPage = userService.findAll(page, size);

        model.addAttribute("users", userPage.getContent());
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", userPage.getTotalPages());
        return "admin-users";
    }

    // Properties Page
    @GetMapping("/properties")
    public String manageProperties(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "5") int size,
            Model model)
    {

        page = Math.max(page, 0);
        size = Math.min(Math.max(size, 1), 50);
        Page<Property> propertyPage = propertyService.findAll(page, size);

        model.addAttribute("properties", propertyPage.getContent());
        model.addAttribute("currentPage", page);
        model.addAttribute("totalPages", propertyPage.getTotalPages());

        return "admin-properties";
    }

    @GetMapping("/update/{id}")
    public String showUpdateUserForm(@PathVariable Long id, Model model) {
        User user = userService.findById(id);
        model.addAttribute("user", user);
        return "edit-user";
    }

    @PostMapping("/users/edit/{id}")
    public String updateUser(@PathVariable Long id, @ModelAttribute User updatedUser) {
        User user = userService.findById(id);
        if(user != null){
            String email = InputRules.normalizeEmail(updatedUser.getEmail());
            String fullName = updatedUser.getFullName() == null ? "" : updatedUser.getFullName().trim();
            String phone = updatedUser.getPhone() == null ? "" : updatedUser.getPhone().trim();
            if (!InputRules.isValidEmail(email) || fullName.isEmpty() || fullName.length() > 100
                    || !InputRules.isValidPhone(phone) || updatedUser.getRole() == null) {
                return "redirect:/admin/users?error=invalidInput";
            }
            // Never leave the site without an admin.
            if (user.getRole() == Role.ADMIN && updatedUser.getRole() != Role.ADMIN
                    && userService.countAdmins() <= 1) {
                return "redirect:/admin/users?error=lastAdmin";
            }
            User sameEmail = userService.findByEmail(email);
            if (sameEmail != null && !sameEmail.getId().equals(id)) {
                return "redirect:/admin/users?error=emailTaken";
            }
            if (updatedUser.getPassword() != null && !updatedUser.getPassword().isEmpty()
                    && (updatedUser.getPassword().length() < 8 || updatedUser.getPassword().length() > 72)) {
                return "redirect:/admin/users?error=weakPassword";
            }
            user.setFullName(fullName);
            user.setEmail(email);
            user.setPhone(phone);
            user.setRole(updatedUser.getRole());
            if(updatedUser.getPassword() != null && !updatedUser.getPassword().isEmpty()){
                user.setPassword(passwordEncoder.encode(updatedUser.getPassword()));
            }
            userService.save(user);
        }
        return "redirect:/admin/users?success=updated";
    }

    // POST (not GET) so it is covered by CSRF protection and can't be fired by a link or image tag.
    @PostMapping("/delete/{id}")
    public String deleteUser(@PathVariable Long id, Principal principal) {
        User currentAdmin = userService.findByEmail(principal.getName());

        if (currentAdmin.getId().equals(id)) {
            // Prevent deleting self
            return "redirect:/admin/users?error=selfDelete";
        }
        if (userService.findById(id).getRole() == Role.ADMIN) {
            // Admin accounts are never deleted from the UI (as the README says).
            return "redirect:/admin/users?error=adminDelete";
        }
        userService.deleteById(id);
        return "redirect:/admin/users?success=deleted";
    }

}
