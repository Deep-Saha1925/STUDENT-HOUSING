package com.deep.studenthousing.service;

import com.deep.studenthousing.entity.Property;
import com.deep.studenthousing.entity.PropertyImage;
import com.deep.studenthousing.exception.ResourceNotFoundException;
import com.deep.studenthousing.repository.BookingRepository;
import com.deep.studenthousing.repository.PropertyImageRepository;
import com.deep.studenthousing.repository.PropertyRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

@Service
public class PropertyService {

    private final PropertyRepository propertyRepository;
    private final ImageUploadService imageUploadService;
    private final PropertyImageRepository propertyImageRepository;
    private final GeoCodingService geoCodingService;
    private final BookingRepository bookingRepository;

    public PropertyService(PropertyRepository propertyRepository, ImageUploadService imageUploadService, PropertyImageRepository propertyImageRepository, GeoCodingService geoCodingService, BookingRepository bookingRepository) {
        this.bookingRepository = bookingRepository;
        this.propertyRepository = propertyRepository;
        this.imageUploadService = imageUploadService;
        this.propertyImageRepository = propertyImageRepository;
        this.geoCodingService = geoCodingService;
    }

    public void save(Property property){
        if(property.getLatitude() == null && property.getCity() != null
                && !property.getCity().isBlank()){
            double[] coords = geoCodingService.getCoordinates(property.getCity(), property.getArea());

            if(coords != null){
                property.setLatitude(coords[0]);
                property.setLongitude(coords[1]);
            }
        }

        propertyRepository.save(property);
    }

    public List<Property> findAll(){
        return propertyRepository.findAll();
    }

    public Page<Property> findAll(int page, int size) {
        Pageable pageable = PageRequest.of(page, size);
        return propertyRepository.findAll(pageable);
    }

    public Property findById(Long propertyId) {
        return propertyRepository.findById(propertyId)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found."));
    }

    public List<Property> findByCityContainingIgnoreCase(String query) {
        return propertyRepository.findByCityContainingIgnoreCase(query);
    }

    public List<Property> searchProperties(String city, Double rent, String rentalType, String gender) {
        return propertyRepository.searchProperties(city, rent, rentalType, gender);
    }


    public void deletePropertyImage(Long imageId){
        PropertyImage propertyImage = propertyImageRepository.findById(imageId)
                .orElseThrow(() -> new RuntimeException("Image not found"));

        // 1. Delete from Cloudinary
        imageUploadService.deleteImage(propertyImage.getImageUrl());

        // 2. Delete from DB
        propertyImageRepository.delete(propertyImage);
    }

    public List<Property> findNearBy(double lat, double lng, double radius) {
        return findNearBy(lat, lng, radius, null, null, null);
    }

    /**
     * Nearby search combined with the same filters as manual search.
     * rentalType ("MONTHLY"/"DAILY"), rent (max, applied to the chosen rental
     * type's price) and gender ("MALE"/"FEMALE"/"FAMILY") are all optional —
     * null means "don't filter on this".
     */
    public List<Property> findNearBy(double lat, double lng, double radius,
                                     String rentalType, Double rent, String gender) {

        // Step 1 — GPS based Haversine
        List<Property> gpsResults = propertyRepository.findNearby(lat, lng, radius, rentalType, rent, gender);

        if (!gpsResults.isEmpty()) {
            return gpsResults;
        }

        // Step 2 — Fallback: reverse geocode → text match
        Map<String, String> location = geoCodingService.getCityAndArea(lat, lng);
        String city = location.get("city");
        String area  = location.get("area");

        if (city.isBlank() && area.isBlank()) {
            return List.of();
        }

        List<Property> textResults = propertyRepository.findByCityOrArea(city, area, rentalType, rent, gender);
        return textResults;
    }


    @Transactional
    public void deleteById(Long propertyId) {
        // Bookings point at the property, so they must go first or the database refuses the delete.
        bookingRepository.deleteByPropertyId(propertyId);
        propertyRepository.deleteById(propertyId);
    }
}