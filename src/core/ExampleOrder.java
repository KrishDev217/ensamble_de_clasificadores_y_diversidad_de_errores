package core;

import java.util.ArrayList;
import java.util.List;

public class ExampleOrder {

    public static class Node {
        public int id;
        public String split;
        public Node left, right, parent;

        public Node(int id, String split) {
            this.id = id;
            this.split = split;
        }
    }

    private Node root;
    private int n;

    public int size() { return n; }

    // --- S04: Búsqueda e inserción ---
    public Node findExample(int id) {
        Node curr = root;
        while (curr != null) {
            if (id < curr.id) curr = curr.left;
            else if (id > curr.id) curr = curr.right;
            else return curr;
        }
        return null;
    }

    public boolean insert(int id, String split) {
        if (root == null) {
            root = new Node(id, split);
            n = 1;
            return true;
        }
        Node curr = root, parent = null;
        while (curr != null) {
            parent = curr;
            if (id < curr.id) curr = curr.left;
            else if (id > curr.id) curr = curr.right;
            else return false; // clave duplicada rechazada
        }
        Node node = new Node(id, split);
        node.parent = parent;
        if (id < parent.id) parent.left = node;
        else parent.right = node;
        n++;
        return true;
    }

    public List<Integer> inorder() {
        List<Integer> out = new ArrayList<>();
        inorderRec(root, out);
        return out;
    }

    private void inorderRec(Node node, List<Integer> out) {
        if (node == null) return;
        inorderRec(node.left, out);
        out.add(node.id);
        inorderRec(node.right, out);
    }

    // --- S05: Eliminación (0, 1 y 2 hijos, splice y raíz) ---
    public boolean dropRejectedRow(int id) {
        Node target = findExample(id);
        if (target == null) return false;
        removeNode(target);
        n--;
        return true;
    }

    private void removeNode(Node u) {
        if (u.left == null || u.right == null) {
            splice(u);
        } else {
            Node succ = u.right;
            while (succ.left != null) succ = succ.left;
            u.id = succ.id;
            u.split = succ.split;
            splice(succ);
        }
    }

    private void splice(Node u) {
        Node child = (u.left != null) ? u.left : u.right;
        Node p = u.parent;
        if (u == root) {
            root = child;
        } else if (p.left == u) {
            p.left = child;
        } else {
            p.right = child;
        }
        if (child != null) child.parent = p;
    }

    public static void main(String[] args) {
        ExampleOrder bst = new ExampleOrder();
        int[] ids = {10, 5, 15, 3, 7, 12, 20};
        for (int id : ids) bst.insert(id, "validation");

        System.out.println("S04 OK | inorder=" + bst.inorder() + " | dup=" + bst.insert(10, "validation"));
        bst.dropRejectedRow(10); // borrar raíz con 2 hijos
        System.out.println("S05 OK | tras borrar raiz 10: " + bst.inorder() + " | size=" + bst.size());
    }
}