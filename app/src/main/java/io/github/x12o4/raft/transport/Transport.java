package io.github.x12o4.raft.transport;
import io.github.x12o4.raft.rpc.RequestVoteRequest;
public interface Transport {
    void sendRequestVote(String peerId, RequestVoteRequest request);
}
