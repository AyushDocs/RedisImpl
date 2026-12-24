package ds;

import java.util.Objects;
import java.util.Optional;
import java.util.Stack;

import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

@AllArgsConstructor
@NoArgsConstructor
public class Trie {
    private static class TrieNode {
        TrieNode[] children;
        Integer value;

        TrieNode() {
            this.children = new TrieNode[10];
        }
    }
    
    private TrieNode root = new TrieNode();

    public void insert(String entryId, Integer value) {
        Objects.requireNonNull(value);

        TrieNode curr = root;
        for (char c : entryId.toCharArray()) {
            int idx = c -'0';

            if (curr.children[idx] == null) {
                curr.children[idx] = new TrieNode();
            }

            curr = curr.children[idx];
        }

        curr.value = value;
    }

    public Optional<Integer> search(String entryId) {
        TrieNode curr = root;

        for (char c : entryId.toCharArray()) {
            int idx = c -'0';

            if (curr.children[idx] == null) {
                return Optional.empty();
            }
            curr = curr.children[idx];
        }

        return Optional.ofNullable(curr.value);
    }

    public Optional<Integer> searchCeil(String entryId) {
        TrieNode curr = root;
        Stack<Pair<TrieNode, Integer>> stack = new Stack<>(); // Pair of TrieNode and visited index

        for (char c : entryId.toCharArray()) {
            int idx = c-'0';
            stack.add(new Pair<>(curr, idx));

            if (curr.children[idx] != null) {
                curr = curr.children[idx];
            } else {
                return findNextEntry(stack).map(node -> node.value);
            }
        }

        return Optional.ofNullable(curr.value);
    }

    private Optional<TrieNode> findNextEntry(Stack<Pair<TrieNode, Integer>> stack) {
        TrieNode curr = null;

        while (!stack.isEmpty() || curr != null) {
            if (curr != null && curr.value != null) return Optional.of(curr);

            int nextIdx = 0;
            if (curr == null) {
                Pair<TrieNode, Integer> pair = stack.pop();
                curr = pair.getKey();
                nextIdx = pair.getValue() + 1;
            }

            TrieNode child = null;
            while (nextIdx <= 9) {
                if (curr.children[nextIdx] != null) {
                    child = curr.children[nextIdx];
                    break;
                }
                nextIdx++;
            }

            curr = child;
        }

        return Optional.empty();
    }


}
