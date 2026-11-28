package foundya.service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class LocalFileStorage implements FileStorage {
    private final File uploadDir;

    public LocalFileStorage() {
        this.uploadDir = new File("uploads");
        if (!uploadDir.exists()) {
            uploadDir.mkdirs();
        }
    }

    @Override
    public String save(File file) {
        if (file == null || !file.exists()) return "";
        try {
            String extension = "";
            int i = file.getName().lastIndexOf('.');
            if (i > 0) {
                extension = file.getName().substring(i);
            }
            String newName = "img_" + System.currentTimeMillis() + "_" + UUID.randomUUID().toString().substring(0, 8) + extension;
            File dest = new File(uploadDir, newName);
            Files.copy(file.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return dest.getPath().replace('\\', '/');
        } catch (IOException e) {
            System.err.println("[LocalFileStorage] File save error: " + e.getMessage());
            return file.getName();
        }
    }

    @Override
    public List<String> saveAll(List<File> files) {
        List<String> paths = new ArrayList<>();
        if (files != null) {
            for (File f : files) {
                String p = save(f);
                if (!p.isEmpty()) paths.add(p);
            }
        }
        return paths;
    }
}
