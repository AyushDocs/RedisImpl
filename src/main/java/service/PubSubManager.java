package service;

import requests.model.Channel;
import requests.model.Client;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

public class PubSubManager {
    private static PubSubManager instance;

    private final Map<String, Channel> channelsMap;

    PubSubManager() {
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

    public boolean subscribe(String channelName, Client client) {
        if (!client.startSubscription()) {
            return false;
        }
        Channel channel = getChannel(channelName);
        channel.attach(client);
        client.subscribeChannel(channel);
        return true;
    }

    public void unsubscribe(String channelName, Client client) {
        Channel channel = channelsMap.get(channelName);
        if (channel != null) {
            channel.detach(client);
            client.unsubscribeChannel(channel);
            removeIfEmpty(channelName, channel);
        } else {
            client.endSubscriptionIfIdle();
        }
    }

    public void disconnect(Client client) {
        for (Channel channel : new HashSet<>(client.getChannels())) {
            channel.detach(client);
            client.unsubscribeChannel(channel);
            removeIfEmpty(channel.getName(), channel);
        }
        client.endSubscriptionIfIdle();
    }

    public int getSubscriberCount(String channelName) {
        Channel channel = channelsMap.get(channelName);
        return channel == null ? 0 : channel.observerCount();
    }

    public void publish(String channelName, String content) {
        Channel channel = channelsMap.get(channelName);
        if (channel != null) {
            channel.notifyObservers(content);
            removeIfEmpty(channelName, channel);
        }
    }

    private void removeIfEmpty(String channelName, Channel channel) {
        if (channel.observerCount() == 0) {
            channelsMap.remove(channelName, channel);
        }
    }
}
