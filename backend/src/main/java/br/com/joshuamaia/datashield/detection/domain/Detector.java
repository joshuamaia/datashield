package br.com.joshuamaia.datashield.detection.domain;

import java.util.List;

/** Extension point of the engine: a new data type only needs a new implementation. */
public interface Detector {
    String id();
    List<Detection> detect(ScanUnit unit);
}
