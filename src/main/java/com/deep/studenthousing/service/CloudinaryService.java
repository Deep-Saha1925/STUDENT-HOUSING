package com.deep.studenthousing.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@Service
public class CloudinaryService {

    @Autowired
    private Cloudinary cloudinary;

    // delete a single file by public_id
    public void deleteFile(String publicId) throws IOException {
        cloudinary.uploader().destroy(publicId, ObjectUtils.emptyMap());
    }

    // delete a whole folder (all files inside it, then its sub-folders, then the folder itself)
    @SuppressWarnings("unchecked")
    public void deleteFolder(String folderPath) throws Exception {
        // Trailing "/" so deleting "owner_1" can never also match "owner_10", "owner_11", ...
        cloudinary.api().deleteResourcesByPrefix(folderPath + "/", ObjectUtils.emptyMap());

        // Cloudinary only deletes empty folders, so remove the property_N sub-folders first.
        // Best effort: the files are already gone even if a folder cannot be removed.
        try {
            Map sub = cloudinary.api().subFolders(folderPath, ObjectUtils.emptyMap());
            Object folders = sub.get("folders");
            if (folders instanceof List<?> list) {
                for (Object f : list) {
                    Object path = ((Map<String, Object>) f).get("path");
                    if (path != null) {
                        cloudinary.api().deleteFolder(path.toString(), ObjectUtils.emptyMap());
                    }
                }
            }
            cloudinary.api().deleteFolder(folderPath, ObjectUtils.emptyMap());
        } catch (Exception ignored) {
            // folder cleanup is cosmetic
        }
    }

}
