package org.flowengine.system.service;

import java.io.InputStream;

public interface ISysOssService {

    String upload(InputStream inputStream, String fileName, String filePath);

    boolean delete(String filePath);

    InputStream download(String filePath);
}
