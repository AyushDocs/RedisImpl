package requests;

import java.util.List;

@FunctionalInterface
public interface RequestCreator {

    Request create(List<String> items);
}
