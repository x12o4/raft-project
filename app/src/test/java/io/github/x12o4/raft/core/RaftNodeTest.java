package io.github.x12o4.raft.core;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertNull;
import io.github.x12o4.raft.rpc.RequestVoteRequest;
import io.github.x12o4.raft.rpc.RequestVoteResponse;
import java.util.Set;


class RaftNodeTest {
    @Test
    void candidateCanStartAnotherElectionAfterTimeout() {
        RaftNode node = new RaftNode("node-1");

        assertTrue(node.becomeCandidate());
        assertTrue(node.becomeCandidate());
        assertEquals(2, node.getCurrentTerm());
        assertTrue(node.becomeLeader());
    }

    @Test
    void leaderCannotStartAnElection() {
        RaftNode node = new RaftNode("node-1");

        assertTrue(node.becomeCandidate());
        assertTrue(node.becomeLeader());

        assertFalse(node.becomeCandidate());
    }

    @Test 
    void returnCorrectID() {
        RaftNode node = new RaftNode("abc");
        assertEquals("abc", node.getNodeId());
    }

    @Test
    void returnCorrectTerm() {
        RaftNode node = new RaftNode("abc");
        assertEquals(0, node.getCurrentTerm());
        node.becomeCandidate();
        assertEquals(1, node.getCurrentTerm());
    }

    @Test
    void returnCorrectVotedFor() {
        RaftNode node = new RaftNode("abc");
        assertNull(node.getVotedFor());
        node.becomeCandidate();
        assertEquals("abc", node.getVotedFor());
    }

    @Test
    void returnCorrectRole() {
        RaftNode node = new RaftNode("abc");
        assertEquals(Role.FOLLOWER, node.getCurrentRole());
        node.becomeCandidate();
        assertEquals(Role.CANDIDATE, node.getCurrentRole());
        node.becomeLeader();
        assertEquals(Role.LEADER, node.getCurrentRole());
    }

    @Test 
    void followerCannotBecomeLeader() {
        RaftNode node = new RaftNode("abc");
        node.becomeFollower(1);
        assertFalse(node.becomeLeader());
    }

    @Test 
    void becomeFollower() {
        RaftNode node = new RaftNode("abc");
        node.becomeCandidate();
        assertTrue(node.becomeFollower(2));
        assertEquals(Role.FOLLOWER, node.getCurrentRole());
        assertEquals(2, node.getCurrentTerm());
        assertNull(node.getVotedFor());
    }

    @Test 
    void sameTerm() {
        RaftNode node = new RaftNode("abc");
        node.becomeCandidate();
        node.becomeFollower(node.getCurrentTerm());
        assertEquals(node.getNodeId(), node.getVotedFor());
        assertEquals("abc", node.getVotedFor());
        assertEquals(Role.FOLLOWER, node.getCurrentRole());
    }

    @Test 
    void lowerTerm() {
        RaftNode node = new RaftNode("abc");
        node.becomeCandidate();
        assertFalse(node.becomeFollower(node.getCurrentTerm() - 1));
        assertEquals(Role.CANDIDATE, node.getCurrentRole());
    }

    @Test 
    void leaderChangesOnHigherTerm() {
        RaftNode node = new RaftNode("abc");
        node.becomeCandidate();
        node.becomeLeader();
        assertTrue(node.becomeFollower(node.getCurrentTerm() + 1));
        assertEquals(Role.FOLLOWER, node.getCurrentRole());
    }

    @Test
    void higherTermRequestMakesNodeStepDownAndGrantVote() {
        RaftNode node = new RaftNode("abc");
        RequestVoteResponse response = node.handleRequestVote(new RequestVoteRequest(10, "def", 0, 0));

        assertEquals(Role.FOLLOWER, node.getCurrentRole());
        assertEquals(10, node.getCurrentTerm());
        assertEquals(10, response.term());
        assertTrue(response.voteGranted());
        assertEquals("def", node.getVotedFor());
    }

    @Test
    void lowerTermRequestIsRefused() {
        RaftNode node = new RaftNode("abc");
        node.becomeCandidate(); // term 1, voted for itself

        RequestVoteResponse response = node.handleRequestVote(new RequestVoteRequest(0, "def", 0, 0));

        assertFalse(response.voteGranted());
        assertEquals(1, response.term());
        assertEquals(Role.CANDIDATE, node.getCurrentRole());
        assertEquals("abc", node.getVotedFor());
    }

    @Test
    void secondCandidateInSameTermIsRefused() {
        RaftNode node = new RaftNode("abc");

        assertTrue(node.handleRequestVote(new RequestVoteRequest(1, "def", 0, 0)).voteGranted());
        assertFalse(node.handleRequestVote(new RequestVoteRequest(1, "ghi", 0, 0)).voteGranted());
        assertEquals("def", node.getVotedFor());
    }

    @Test
    void sameCandidateAskingTwiceIsGrantedBothTimes() {
        RaftNode node = new RaftNode("abc");
        RequestVoteRequest request = new RequestVoteRequest(1, "def", 0, 0);

        assertTrue(node.handleRequestVote(request).voteGranted());
        assertTrue(node.handleRequestVote(request).voteGranted());
    }

    @Test
    void majoritySizeIsCalculatedCorrectly() {
        assertEquals(1, new RaftNode("abc").majoritySize());
        assertEquals(2, new RaftNode("abc", Set.of("def")).majoritySize());
        assertEquals(2, new RaftNode("abc", Set.of("def", "ghi")).majoritySize());
        assertEquals(3, new RaftNode("abc", Set.of("def", "ghi", "jkl")).majoritySize());
        assertEquals(3, new RaftNode("abc", Set.of("def", "ghi", "jkl", "mno")).majoritySize());
    }
    @Test
    void twoNodeClusterElection() {
        RaftNode node1 = new RaftNode("abc", Set.of("def"));
        RaftNode node2 = new RaftNode("def", Set.of("abc"));

        assertTrue(node1.becomeCandidate());
        RequestVoteResponse response = node2.handleRequestVote(new RequestVoteRequest(node1.getCurrentTerm(), node1.getNodeId(), 0, 0));
        assertEquals(Role.CANDIDATE, node1.getCurrentRole());
        node1.handleRequestVoteResponse(response, "def");
        assertEquals(Role.LEADER, node1.getCurrentRole());

    }

    @Test 
    void fourNodeClusterElection() {
        RaftNode node1 = new RaftNode("abc", Set.of("def", "ghi", "jkl"));
        RaftNode node2 = new RaftNode("def", Set.of("abc", "ghi", "jkl"));
        RaftNode node3 = new RaftNode("ghi", Set.of("abc", "def", "jkl"));
        RaftNode node4 = new RaftNode("jkl", Set.of("abc", "def", "ghi"));

        assertTrue(node1.becomeCandidate());
        RequestVoteResponse response2 = node2.handleRequestVote(new RequestVoteRequest(node1.getCurrentTerm(), node1.getNodeId(), 0, 0));
        node1.handleRequestVoteResponse(response2, "def");
        assertEquals(Role.CANDIDATE, node1.getCurrentRole());
        RequestVoteResponse response3 = node3.handleRequestVote(new RequestVoteRequest(node1.getCurrentTerm(), node1.getNodeId(), 0, 0));
        node1.handleRequestVoteResponse(response3, "ghi");
        assertEquals(Role.LEADER, node1.getCurrentRole());
        RequestVoteResponse response4 = node4.handleRequestVote(new RequestVoteRequest(node1.getCurrentTerm(), node1.getNodeId(), 0, 0));
        node1.handleRequestVoteResponse(response4, "jkl");
        assertEquals(Role.LEADER, node1.getCurrentRole());
    }

    @Test 
    void refusedVoteDoesntCount() {
        RaftNode node1 = new RaftNode("abc", Set.of("def", "ghi"));
        RaftNode node2 = new RaftNode("def", Set.of("abc", "ghi"));

        assertTrue(node1.becomeCandidate());
        assertTrue(node2.handleRequestVote(new RequestVoteRequest(node1.getCurrentTerm(), "ghi", 0, 0)).voteGranted());

        RequestVoteResponse refusedResponse = node2.handleRequestVote(
                new RequestVoteRequest(node1.getCurrentTerm(), node1.getNodeId(), 0, 0));
        assertFalse(refusedResponse.voteGranted());
        node1.handleRequestVoteResponse(refusedResponse, "def");
        assertEquals(Role.CANDIDATE, node1.getCurrentRole());
    }

    @Test
    void higherTermResponseMakesNodeStepDown() {
        RaftNode node1 = new RaftNode("abc", Set.of("def", "ghi"));
        RaftNode node2 = new RaftNode("def", Set.of("abc", "ghi"));

        assertTrue(node1.becomeCandidate());
        assertTrue(node2.handleRequestVote(new RequestVoteRequest(node1.getCurrentTerm(), "ghi", 0, 0)).voteGranted());

        RequestVoteResponse higherTermResponse = new RequestVoteResponse(node1.getCurrentTerm() + 1, false);
        node1.handleRequestVoteResponse(higherTermResponse, "def");
        assertEquals(Role.FOLLOWER, node1.getCurrentRole());
        assertNull(node1.getVotedFor());
    }

    @Test
    void lowerTermResponseIsIgnored() {
        RaftNode node1 = new RaftNode("abc", Set.of("def", "ghi"));
        assertTrue(node1.becomeCandidate());
        RequestVoteResponse lowerTermResponse = new RequestVoteResponse(node1.getCurrentTerm() - 1, true);
        node1.handleRequestVoteResponse(lowerTermResponse, "def");
        assertEquals(Role.CANDIDATE, node1.getCurrentRole());
    }

    @Test 
    void fiveClusterSameVoter() {
        RaftNode node1 = new RaftNode("abc", Set.of("def", "ghi", "jkl", "mno"));
        RaftNode node2 = new RaftNode("def", Set.of("abc", "ghi", "jkl", "mno"));
        RaftNode node4 = new RaftNode("jkl", Set.of("abc", "def", "ghi", "mno"));
        RaftNode node5 = new RaftNode("mno", Set.of("abc", "def", "ghi", "jkl"));

        assertTrue(node1.becomeCandidate());
        RequestVoteResponse response2 = node2.handleRequestVote(new RequestVoteRequest(node1.getCurrentTerm(), node1.getNodeId(), 0, 0));
        node1.handleRequestVoteResponse(response2, "def");
        assertEquals(Role.CANDIDATE, node1.getCurrentRole());
        node1.handleRequestVoteResponse(response2, "def");
        assertEquals(Role.CANDIDATE, node1.getCurrentRole());
        RequestVoteResponse response4 = node4.handleRequestVote(new RequestVoteRequest(node1.getCurrentTerm(), node1.getNodeId(), 0, 0));
        node1.handleRequestVoteResponse(response4, "jkl");
        assertEquals(Role.LEADER, node1.getCurrentRole());
        RequestVoteResponse response5 = node5.handleRequestVote(new RequestVoteRequest(node1.getCurrentTerm(), node1.getNodeId(), 0, 0));
        node1.handleRequestVoteResponse(response5, "mno");
        assertEquals(Role.LEADER, node1.getCurrentRole());
    }

    @Test
    void leaderStepsDownOnHigherTermResponse() {
        RaftNode node1 = new RaftNode("abc", Set.of("def", "ghi"));
        node1.becomeCandidate();
        node1.becomeLeader();
        assertEquals(Role.LEADER, node1.getCurrentRole());
        RequestVoteResponse higherTermResponse = new RequestVoteResponse(node1.getCurrentTerm() + 1, false);
        node1.handleRequestVoteResponse(higherTermResponse, "def");
        assertEquals(Role.FOLLOWER, node1.getCurrentRole());
    }
}
