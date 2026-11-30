package io.github.x12o4.raft.transport;
import java.util.ArrayList;
import java.util.List;
import io.github.x12o4.raft.rpc.RequestVoteRequest;

public class FakeTransport implements Transport {
    public record SentRequest(String peerId, RequestVoteRequest request) {}

    public final List<SentRequest> sentRequests = new ArrayList<>();

    @Override
    public void sendRequestVote(String peerId, RequestVoteRequest request) {
        sentRequests.add(new SentRequest(peerId, request));
    }
}
