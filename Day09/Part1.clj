(ns rectangle-solver
  (:require [clojure.string :as str]))

(defn parse-coords [data]
  (->> (str/split-lines data)
       (map #(str/split % #","))
       (map (fn [[x y]] [(Integer/parseInt x) (Integer/parseInt y)]))
       vec))

(defn calc-area [[x1 y1] [x2 y2]]
  (let [width  (inc (Math/abs (- x1 x2)))
        height (inc (Math/abs (- y1 y2)))]
    (* width height)))

(defn find-max-rectangle [data]
  (let [points (parse-coords data)
        n (count points)]
    (apply max
           (for [i (range n)
                 j (range (inc i) n)]
             (calc-area (nth points i) (nth points j))))))

(let [args *command-line-args*]
  (if (= 1 (count args))
    (let [filename (first args)]
      (let [input (slurp filename)]
        (println "Largest Rectangle Area:" (find-max-rectangle input)))
      )
    (println "Usage: clojure <script-name.clj> <input-file>")))
