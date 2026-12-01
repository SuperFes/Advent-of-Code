(ns elf-rect.core
  (:require [clojure.string :as str]))

;; --- 1. INPUT ---
(def input-str "7,1
11,1
11,7
9,7
9,5
2,5
2,3
7,3")

(defn parse-points [s]
  (->> (str/split-lines s)
       (map #(str/split % #","))
       (map (fn [[x y]] [(Integer/parseInt (str/trim x))
                         (Integer/parseInt (str/trim y))]))
       vec))

;; --- 2. GEOMETRY UTILS ---

(defn point-in-polygon?
  "Ray casting algorithm. Checks if [px py] is inside or on boundary."
  [[px py] polygon]
  (let [n (count polygon)]
    (loop [i 0 j (dec n) inside? false]
      (if (= i n)
        inside?
        (let [[xi yi] (nth polygon i)
              [xj yj] (nth polygon j)
              intersect? (and (or (and (> yi py) (<= yj py))
                                  (and (> yj py) (<= yi py)))
                              (< px (+ (/ (* (- xj xi) (- py yi))
                                          (- yj yi))
                                       xi)))]
          (if (and (= py yi) (= py yj) (<= px (max xi xj)) (>= px (min xi xj)))
            true ;; On horizontal boundary
            (recur (inc i) i (if intersect? (not inside?) inside?))))))))

(defn segment-intersects-rect-interior?
  "Returns true if a polygon edge (p1-p2) slices through the INTERIOR of the rect.
   Touching the boundary of the rect is allowed (Red/Green tiles)."
  [[[x1 y1] [x2 y2]] {:keys [min-x max-x min-y max-y]}]
  (let [seg-min-x (min x1 x2) seg-max-x (max x1 x2)
        seg-min-y (min y1 y2) seg-max-y (max y1 y2)
        is-vertical? (= x1 x2)]
    (if is-vertical?
      ;; Vertical Edge: Must be strictly between Rect X's AND overlap Rect Ys
      (and (> x1 min-x) (< x1 max-x)
           (< seg-min-y max-y) (> seg-max-y min-y))
      ;; Horizontal Edge: Must be strictly between Rect Y's AND overlap Rect Xs
      (and (> y1 min-y) (< y1 max-y)
           (< seg-min-x max-x) (> seg-max-x min-x)))))

(defn get-rect-data [[x1 y1] [x2 y2]]
  (let [min-x (min x1 x2) max-x (max x1 x2)
        min-y (min y1 y2) max-y (max y1 y2)]
    {:min-x min-x :max-x max-x
     :min-y min-y :max-y max-y
     :corners [[min-x min-y] [max-x min-y] [max-x max-y] [min-x max-y]]
     :center  [(+ min-x (/ (- max-x min-x) 2.0))
               (+ min-y (/ (- max-y min-y) 2.0))]
     ;; Inclusive Area (counting tiles)
     :area    (* (inc (- max-x min-x)) (inc (- max-y min-y)))}))

(defn rect-valid? [rect poly]
  (let [edges (map vector poly (concat (rest poly) [(first poly)]))]
    (and
      ;; 1. Center must be inside (catches simple 'outside' cases)
      (point-in-polygon? (:center rect) poly)
      ;; 2. All 4 corners must be inside or on boundary
      (every? #(point-in-polygon? % poly) (:corners rect))
      ;; 3. CRITICAL: No polygon edge may slice through the rectangle's interior
      (not-any? #(segment-intersects-rect-interior? % rect) edges))))

;; --- 3. SOLVER ---

(defn solve [input]
  (let [points (parse-points input)
        ;; Generate pairs of "Red Tiles" (vertices)
        pairs (for [i (range (count points))
                    j (range (inc i) (count points))]
                [(nth points i) (nth points j)])]

    (let [best-rect (->> pairs
                         (map #(apply get-rect-data %))
                         (filter #(rect-valid? % points))
                         (sort-by :area >)
                         first)]
      (if best-rect
        best-rect
        {:area 0 :msg "No valid rect found"}))))

;; Run and Print
(let [result (solve input-str)]
  (println "Largest Area:" (:area result))
  (println "Coordinates:"
           [(:min-x result) (:min-y result)]
           "to"
           [(:max-x result) (:max-y result)]))

(let [args *command-line-args*]
  (if (= 1 (count args))
    (let [filename (first args)]
      (let [input (slurp filename)
            result (solve input)]
        (println "Largest Area:" (:area result))
        (println "Coordinates:"
                 [(:min-x result) (:min-y result)]
                 "to"
                 [(:max-x result) (:max-y result)]))
      )
    (println "Usage: clojure <script-name.clj> <input-file>")))
