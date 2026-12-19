package service;

import requests.model.Channel;
import requests.model.Client;

import java.util.HashMap;
import java.util.Map;

public class PubSubManager {
    private static PubSubManager instance;

    private final Map<String, Channel> channelsMap;

    // Private constructor to enforce singleton pattern
    private PubSubManager() {
        this.channelsMap = new HashMap<>();
    }

    public static PubSubManager getInstance() {
        if (instance == null) {
            instance = new PubSubManager();
        }

        return instance;
    }

    public Channel getChannel(String channelName) {
        return channelsMap.computeIfAbsent(channelName, Channel::new);
    }

    public void subscribe(String channelName, Client client) {
        Channel channel = getChannel(channelName);
        channel.attach(client);
        client.subscribeChannel(channel);
    }

    public void unsubscribe(String channelName, Client client) {
        Channel channel = getChannel(channelName);
        channel.detach(client);
        client.unsubscribeChannel(channel);
    }

    public int getSubscriberCount(String channelName) {
        return getChannel(channelName).observerCount();
    }

    public void publish(String channelName, String content) {
        getChannel(channelName).notifyObservers(content);
    }
}
