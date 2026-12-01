package com.deep.studenthousing.controller;

import com.deep.studenthousing.entity.Role;
import com.deep.studenthousing.entity.User;
import com.deep.studenthousing.service.UserService;
import com.deep.studenthousing.util.InputRules;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;

@Controller
@RequestMapping("/users")
public class UserController {

    @Autowired
    private PasswordEncoder passwordEncoder;
    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    // registration form
    @GetMapping("/register")
    public String registerForm(Model model, Authentication authentication) {

        if(authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))){

            model.addAttribute("user", new User());
            return "register";
        }
        // redirect non-admins
        return "redirect:/access-denied";
    }

    @PostMapping("/register")
    public String register(@ModelAttribute("user") User user, Authentication authentication, Model model) {

        String email = InputRules.normalizeEmail(user.getEmail());
        String fullName = user.getFullName() == null ? "" : user.getFullName().trim();
        String phone = user.getPhone() == null ? "" : user.getPhone().trim();
        if (!InputRules.isValidEmail(email)) {
            model.addAttribute("errorMessage", "Please enter a valid email address.");
            return "error-page";
        }
        if (fullName.isEmpty() || fullName.length() > 100 || !InputRules.isValidPhone(phone)) {
            model.addAttribute("errorMessage", "Please enter a valid name and phone number.");
            return "error-page";
        }
        user.setEmail(email);
        user.setFullName(fullName);
        user.setPhone(phone);

        if(userService.findByEmail(email) != null){
            model.addAttribute("errorMessage", "Email already exists.");
            return "error-page";
        }

        if(authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"))){

            if (user.getPassword() == null || user.getPassword().length() < 8 || user.getPassword().length() > 72
                    || user.getRole() == null) {
                model.addAttribute("errorMessage", "Password must be 8-72 characters and a role must be chosen.");
                return "error-page";
            }
            user.setId(null);   // always create a new account, never overwrite an existing one
            user.setPassword(passwordEncoder.encode(user.getPassword()));
            userService.save(user);
            return "redirect:/admin/dashboard?success";
        }
        return "redirect:/access-denied";
    }
}
