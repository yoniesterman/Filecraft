package com.scriptedgenius.filemanager.core.shizuku;

import com.scriptedgenius.filemanager.core.shizuku.PrivilegedFileItem;

interface IPrivilegedFileService {
    List<PrivilegedFileItem> listFiles(String path, boolean showHidden);
    boolean copyFile(String srcPath, String destPath);
    boolean moveFile(String srcPath, String destPath);
    boolean renameFile(String path, String newName);
    boolean deleteRecursive(String path);
    boolean mkdirs(String path);
    boolean exists(String path);
    void destroy();
}
