package foundya.service;

import java.io.File;
import java.util.List;

public interface FileStorage {
    String save(File file);
    List<String> saveAll(List<File> files);
}
