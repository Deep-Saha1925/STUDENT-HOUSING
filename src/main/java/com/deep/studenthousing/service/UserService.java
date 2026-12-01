package com.deep.studenthousing.service;

import com.deep.studenthousing.entity.Property;
import com.deep.studenthousing.entity.User;
import com.deep.studenthousing.exception.UserNotFoundException;
import com.deep.studenthousing.repository.BookingRepository;
import com.deep.studenthousing.repository.PropertyRepository;
import com.deep.studenthousing.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

import static com.deep.studenthousing.entity.Role.ADMIN;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final PropertyRepository propertyRepository;
    private final CloudinaryService cloudinaryService;
    private final BookingRepository bookingRepository;

    public UserService(UserRepository userRepository, PropertyRepository propertyRepository, CloudinaryService cloudinaryService, BookingRepository bookingRepository) {
        this.bookingRepository = bookingRepository;
        this.userRepository = userRepository;
        this.propertyRepository = propertyRepository;
        this.cloudinaryService = cloudinaryService;
    }

    public User save(User user){
        return userRepository.save(user);
    }

    public Page<User> findAll(int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        return userRepository.findAll(pageable);
    }


    public User findById(Long ownerId) {
        return userRepository.findById(ownerId).orElseThrow(() -> new UserNotFoundException("User not found with id: " + ownerId));
    }

    public List<Property> findByOwner(User owner) {
        return propertyRepository.findByOwner(owner);
    }

    public User findByEmail(String email) {
        return userRepository.findByEmail(email);
    }

    public long countAdmins() {
        return userRepository.countByRole(ADMIN);
    }

    @Transactional
    public void deleteById(Long id) {

        User user = userRepository.findById(id).orElseThrow(() -> new RuntimeException("User not found!!"));

        // Uploads live under student-housing/owner_<id>/ (see ImageUploadService).
        String folderPath = "student-housing/owner_" + user.getId();

        try{
            cloudinaryService.deleteFolder(folderPath);
        } catch (Exception e) {
            System.out.println("Failed to delete Cloudinary folder: " + e.getMessage());
        }

        // Bookings reference both students and properties; remove them first so the
        // database does not refuse to delete the user (or the user's listings).
        bookingRepository.deleteByStudentId(id);
        for (Property p : propertyRepository.findByOwner(user)) {
            bookingRepository.deleteByPropertyId(p.getId());
        }

        userRepository.delete(user);
    }

    public User findFirstByRole() {
        return userRepository.findFirstByRole(ADMIN).get();
    }
}
