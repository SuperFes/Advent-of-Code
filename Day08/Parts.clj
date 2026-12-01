(ns junction-circuits
  (:require [clojure.string :as str]))

(defn parse-input [input]
  (->> (str/split-lines input)
       (mapv (fn [line]
               (mapv parse-long (str/split line #","))))))

(defn dist-sq [p1 p2]
  (reduce + (map (fn [a b] (let [d (- a b)] (* d d))) p1 p2)))

(defn find-root
  "Finds the representative root of a node 'i' in the parent map.
   Uses path compression (implicitly via recursion/updates would be faster
   in an atom, but this is a pure functional approach)."
  [parents i]
  (if (= i (parents i))
    i
    (recur parents (parents i))))

(defn unify
  "Merges the sets containing i and j if they are different.
   Returns updated [parents sizes] vector."
  [[parents sizes] i j]
  (let [root-i (find-root parents i)
        root-j (find-root parents j)]
    (if (= root-i root-j)
      [parents sizes]
      (let [new-size (+ (sizes root-i) (sizes root-j))
            new-parents (assoc parents root-j root-i)
            new-sizes (-> sizes
                          (assoc root-i new-size)
                          (assoc root-j 0))]
        [new-parents new-sizes]))))

(defn get-groups
  "Converts the flat parents vector into a map of {root-id [member-ids]}"
  [parents]
  (reduce (fn [groups i]
            (let [root (find-root parents i)]
              (update groups root (fnil conj []) i)))
          {}
          (range (count parents))))

(defn solve-circuits [input limit]
  (let [points (parse-input input)
        n (count points)
        initial-state [(vec (range n)) (vec (repeat n 1))]

        edges (for [i (range n)
                    j (range (inc i) n)]
                {:p1 (points i)
                 :p2 (points j)
                 :idx1 i
                 :idx2 j
                 :dist (dist-sq (points i) (points j))})

        sorted-edges (sort-by :dist edges)

        edges-to-process (take limit sorted-edges)]

    (let [[final-parents final-sizes]
          (reduce (fn [state edge]
                    (println edge)
                    (unify state (:idx1 edge) (:idx2 edge)))
                  initial-state
                  edges-to-process)

          active-sizes (filter pos? final-sizes)
          largest-circuits (sort > active-sizes)]

      {:limit limit
       :circuit-count (count active-sizes)
       :circuits active-sizes
       :circuit-sizes largest-circuits
       :answer (reduce * (take 3 largest-circuits))})))

(defn solve-final-connection [input]
  (let [points (parse-input input)
        n (count points)

        edges (for [i (range n) j (range (inc i) n)]
                {:idx1 i :idx2 j
                 :p1 (points i) :p2 (points j)
                 :dist (dist-sq (points i) (points j))})

        sorted-edges (sort-by :dist edges)

        initial-state {:parents (vec (range n))
                       :num-groups n}]

    (reduce (fn [{:keys [parents num-groups]} edge]
              (let [root-a (find-root parents (:idx1 edge))
                    root-b (find-root parents (:idx2 edge))]

                (if (= root-a root-b)
                  {:parents parents :num-groups num-groups}

                  (let [new-parents (assoc parents root-b root-a)
                        new-count (dec num-groups)]

                    (if (= new-count 1)
                      (reduced
                        (let [p1 (:p1 edge)
                              p2 (:p2 edge)
                              x1 (first p1)
                              x2 (first p2)]
                          {:status "Connected"
                           :last-p1 p1
                           :last-p2 p2
                           :x-product (* x1 x2)}))

                      {:parents new-parents
                       :num-groups new-count})))))
            initial-state
            sorted-edges)))

(let [args *command-line-args*]
  (if (= 1 (count args))
    (let [filename (first args)]
      (let [input (slurp filename)]
        (def result (solve-circuits input 10))
        (println "Circuits:" (:circuits result))
        (println "Circuit Sizes:" (:circuit-sizes result))
        (println "Product of top 3:" (:answer result))
        (def result2 (solve-final-connection input))
        (println "Last connection between:" (:last-p1 result2) "and" (:last-p2 result2))
        (println "Product of X coordinates:" (:x-product result2))
        )
      )
    (println "Usage: clojure <script-name.clj> <input-file>")))
