package com.curso._306_2;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class ArvoreB {

    private static final String SEPARATOR = "============================================================";

    public static void main(String[] args) {
        BTree tree = new BTree(4);
        int[] valuesToInsert = {
                1, 3, 7, 10, 11, 13, 14, 15, 18, 16, 19, 24,
                25, 26, 21, 4, 5, 20, 22, 2, 17, 12, 6
        };
        int[] valuesToRemove = {6, 13, 7, 4, 2, 16};

        for (int value : valuesToInsert) {
            tree.insert(value);
        }

        printTitle("ARVORE B - ORDEM 4");
        System.out.println("Valores inseridos:");
        System.out.println(formatValues(valuesToInsert));
        System.out.println();
        System.out.println("Estado inicial:");
        tree.print();

        for (int value : valuesToRemove) {
            printSeparator();
            System.out.println(tree.remove(value));
            System.out.println("Árvore apos a remoção:");
            tree.print();
        }
    }

    private static void printTitle(String title) {
        System.out.println(SEPARATOR);
        System.out.println(title);
        System.out.println(SEPARATOR);
    }

    private static void printSeparator() {
        System.out.println();
        System.out.println(SEPARATOR);
    }

    private static String formatValues(int[] values) {
        StringBuilder builder = new StringBuilder("[");
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                builder.append(", ");
            }
            builder.append(values[i]);
        }
        return builder.append("]").toString();
    }

    private static class BTree {

        private final int order;
        private final int minDegree;
        private Node root;

        private BTree(int order) {
            if (order < 3) {
                throw new IllegalArgumentException("A ordem deve ser pelo menos 3.");
            }

            this.order = order;
            this.minDegree = (int) Math.ceil(order / 2.0);
            this.root = new Node(true);
        }

        private void insert(int key) {
            if (root.keys.size() == maxKeys()) {
                Node newRoot = new Node(false);
                newRoot.children.add(root);
                splitChild(newRoot, 0);
                root = newRoot;
            }

            insertNonFull(root, key);
        }

        private String remove(int key) {
            DeleteReport report = new DeleteReport(key);
            remove(root, key, report);

            if (!root.leaf && root.keys.isEmpty()) {
                root = root.children.get(0);
            }

            return report.message();
        }

        private void print() {
            print(root, 0);
            System.out.println();
        }

        private void insertNonFull(Node node, int key) {
            int i = node.keys.size() - 1;

            if (node.leaf) {
                while (i >= 0 && key < node.keys.get(i)) {
                    i--;
                }
                node.keys.add(i + 1, key);
                return;
            }

            while (i >= 0 && key < node.keys.get(i)) {
                i--;
            }
            i++;

            if (node.children.get(i).keys.size() == maxKeys()) {
                splitChild(node, i);
                if (key > node.keys.get(i)) {
                    i++;
                }
            }

            insertNonFull(node.children.get(i), key);
        }

        private void splitChild(Node parent, int childIndex) {
            Node fullChild = parent.children.get(childIndex);
            Node rightChild = new Node(fullChild.leaf);
            int medianIndex = minDegree - 1;
            int median = fullChild.keys.get(medianIndex);

            rightChild.keys.addAll(fullChild.keys.subList(medianIndex + 1, fullChild.keys.size()));
            fullChild.keys.subList(medianIndex, fullChild.keys.size()).clear();

            if (!fullChild.leaf) {
                rightChild.children.addAll(fullChild.children.subList(minDegree, fullChild.children.size()));
                fullChild.children.subList(minDegree, fullChild.children.size()).clear();
            }

            parent.keys.add(childIndex, median);
            parent.children.add(childIndex + 1, rightChild);
        }

        private void remove(Node node, int key, DeleteReport report) {
            int index = findKeyIndex(node, key);

            if (index < node.keys.size() && node.keys.get(index) == key) {
                if (node.leaf) {
                    boolean noUnderflow = node == root || node.keys.size() > minKeys();
                    node.keys.remove(index);
                    if (noUnderflow) {
                        report.recordLeafWithoutUnderflow();
                    } else {
                        report.recordLeafWithUnderflow();
                    }
                    return;
                }

                removeFromInternalNode(node, index, report);
                return;
            }

            if (node.leaf) {
                report.recordNotFound();
                return;
            }

            boolean lastChild = index == node.keys.size();
            Node child = node.children.get(index);

            if (child.keys.size() == minKeys()) {
                fillChild(node, index, report);
                if (lastChild && index > node.keys.size()) {
                    index--;
                }
            }

            remove(node.children.get(index), key, report);
        }

        private void removeFromInternalNode(Node node, int index, DeleteReport report) {
            int key = node.keys.get(index);
            Node leftChild = node.children.get(index);
            Node rightChild = node.children.get(index + 1);

            if (leftChild.keys.size() >= minDegree) {
                int predecessor = getPredecessor(leftChild);
                node.keys.set(index, predecessor);
                report.recordInternalReplacement(predecessor);
                remove(leftChild, predecessor, report);
                return;
            }

            if (rightChild.keys.size() >= minDegree) {
                int successor = getSuccessor(rightChild);
                node.keys.set(index, successor);
                report.recordInternalReplacement(successor);
                remove(rightChild, successor, report);
                return;
            }

            mergeChildren(node, index);
            report.recordMerge();
            remove(leftChild, key, report);
        }

        private void fillChild(Node parent, int childIndex, DeleteReport report) {
            if (childIndex > 0 && parent.children.get(childIndex - 1).keys.size() >= minDegree) {
                borrowFromPrevious(parent, childIndex);
                report.recordRedistribution();
                return;
            }

            if (childIndex < parent.children.size() - 1
                    && parent.children.get(childIndex + 1).keys.size() >= minDegree) {
                borrowFromNext(parent, childIndex);
                report.recordRedistribution();
                return;
            }

            if (childIndex < parent.children.size() - 1) {
                mergeChildren(parent, childIndex);
            } else {
                mergeChildren(parent, childIndex - 1);
            }
            report.recordMerge();
        }

        private void borrowFromPrevious(Node parent, int childIndex) {
            Node child = parent.children.get(childIndex);
            Node sibling = parent.children.get(childIndex - 1);

            child.keys.add(0, parent.keys.get(childIndex - 1));
            if (!child.leaf) {
                child.children.add(0, sibling.children.remove(sibling.children.size() - 1));
            }

            parent.keys.set(childIndex - 1, sibling.keys.remove(sibling.keys.size() - 1));
        }

        private void borrowFromNext(Node parent, int childIndex) {
            Node child = parent.children.get(childIndex);
            Node sibling = parent.children.get(childIndex + 1);

            child.keys.add(parent.keys.get(childIndex));
            if (!child.leaf) {
                child.children.add(sibling.children.remove(0));
            }

            parent.keys.set(childIndex, sibling.keys.remove(0));
        }

        private void mergeChildren(Node parent, int leftChildIndex) {
            Node leftChild = parent.children.get(leftChildIndex);
            Node rightChild = parent.children.remove(leftChildIndex + 1);

            leftChild.keys.add(parent.keys.remove(leftChildIndex));
            leftChild.keys.addAll(rightChild.keys);

            if (!leftChild.leaf) {
                leftChild.children.addAll(rightChild.children);
            }
        }

        private int getPredecessor(Node node) {
            Node current = node;
            while (!current.leaf) {
                current = current.children.get(current.children.size() - 1);
            }
            return current.keys.get(current.keys.size() - 1);
        }

        private int getSuccessor(Node node) {
            Node current = node;
            while (!current.leaf) {
                current = current.children.get(0);
            }
            return current.keys.get(0);
        }

        private int findKeyIndex(Node node, int key) {
            int index = 0;
            while (index < node.keys.size() && node.keys.get(index) < key) {
                index++;
            }
            return index;
        }

        private int maxKeys() {
            return order - 1;
        }

        private int minKeys() {
            return minDegree - 1;
        }

        private void print(Node node, int level) {
            System.out.println("  ".repeat(level) + "Nível " + level + " " + node.keys);
            if (!node.leaf) {
                for (Node child : node.children) {
                    print(child, level + 1);
                }
            }
        }

        private static class Node {
            private final List<Integer> keys = new ArrayList<>();
            private final List<Node> children = new ArrayList<>();
            private final boolean leaf;

            private Node(boolean leaf) {
                this.leaf = leaf;
            }
        }

        private static class DeleteReport {
            private final int key;
            private String mainCase;

            private DeleteReport(int key) {
                this.key = key;
            }

            private void recordLeafWithoutUnderflow() {
                recordIfEmpty("Folha sem underflow");
            }

            private void recordLeafWithUnderflow() {
                recordIfEmpty("Folha com underflow");
            }

            private void recordRedistribution() {
                recordIfEmpty("Redistribuição");
            }

            private void recordMerge() {
                recordIfEmpty("Fusão");
            }

            private void recordInternalReplacement(int replacement) {
                mainCase = "Substituído por: " + replacement;
            }

            private void recordNotFound() {
                recordIfEmpty("Valor não encontrado");
            }

            private void recordIfEmpty(String description) {
                if (mainCase == null) {
                    mainCase = description;
                }
            }

            private String message() {
                return "Remoção " + key + "\nCaso: " + mainCase;
            }
        }
    }
}
