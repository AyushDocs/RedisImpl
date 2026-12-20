package requests.master.keys;

import repository.RepositoryManager;
import repository.Storage;
import requests.AbstractRequest;
import requests.model.Command;
import requests.model.Response;
import util.RespSerializer;

import java.util.ArrayList;
import java.util.List;

/** KEYS with a minimal glob: '*' (any run) and '?' (single char). O(n) scan. */
public class KeysMasterRequest extends AbstractRequest {
    private final String pattern;

    public KeysMasterRequest(String pattern) {
        super(Command.KEYS);
        this.pattern = pattern;
    }

    @Override
    public Response doExecute() {
        Storage<String, String> storage = RepositoryManager.getInstance();
        List<String> matched = new ArrayList<>();
        for (String key : storage.keys()) {
            if (globMatches(pattern, key)) matched.add(key);
        }
        return new Response(RespSerializer.asArray(matched));
    }

    static boolean globMatches(String pattern, String value) {
        int p = 0, v = 0, star = -1, retry = 0;
        while (v < value.length()) {
            if (p < pattern.length() && (pattern.charAt(p) == '?' || pattern.charAt(p) == value.charAt(v))) {
                p++;
                v++;
            } else if (p < pattern.length() && pattern.charAt(p) == '*') {
                star = p++;
                retry = v;
            } else if (star != -1) {
                p = star + 1;
                v = ++retry;
            } else {
                return false;
            }
        }
        while (p < pattern.length() && pattern.charAt(p) == '*') p++;
        return p == pattern.length();
    }
}
