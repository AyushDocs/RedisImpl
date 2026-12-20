package requests.model;

import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;

@Slf4j
public class Channel implements Subject {
    private final String name;
    private final Set<Observer> observers;

    public Channel(String name) {
        this.name = name;
        this.observers = new HashSet<>();
    }

    public String getName() {
        return name;
    }

    @Override
    public void attach(Observer observer) {
        observers.add(observer);
    }

    @Override
    public void detach(Observer observer) {
        observers.remove(observer);
    }

    @Override
    public int observerCount() {
        return observers.size();
    }

    @Override
    public void notifyObservers(String content) {
        PubSubMessage message = new PubSubMessage(name, content);
        for (Observer observer : new HashSet<>(observers)) {
            try {
                observer.update(message);
            } catch (IOException e) {
                log.error("Message delivery failed for observer on channel {}", name, e);
                observers.remove(observer);
                if (observer instanceof Client client) {
                    client.unsubscribeChannel(this);
                }
            }
        }
    }

    @Override
    public boolean equals(Object o) {
        if (o == null || getClass() != o.getClass()) return false;
        Channel channel = (Channel) o;
        return Objects.equals(name, channel.name);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(name);
    }
}
