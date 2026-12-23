package core;

import requests.model.Client;

import lombok.Data;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Data
public class Replica {
    private final Client client;
    private int bytesProcessed;

}
