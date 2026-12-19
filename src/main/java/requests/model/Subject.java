package requests.model;

public interface Subject {
    void attach(Observer observer);

    void detach(Observer observer);

    int observerCount();

    void notifyObservers(String content);
}
