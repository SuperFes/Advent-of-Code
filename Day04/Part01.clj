(defn file-to-char-grid [filename]
  (let [content (slurp filename)
        lines   (clojure.string/split-lines content)]
    (mapv vec lines)))

(defn get-matching-neighbors [grid row col target-char]
  (let [
        deltas [[-1 -1] [-1 0] [-1 1]
                [ 0 -1]        [ 0 1]
                [ 1 -1] [ 1 0] [ 1 1]]]

    (for [[dr dc] deltas
          :let [nr (+ row dr)
                nc (+ col dc)]
          :when (= target-char (get-in grid [nr nc]))]
      [nr nc])))

(defn at-ats [grid x y]
  (if (= (get-in grid [y x]) \@)
    (count (get-matching-neighbors grid y x \@))
    10
    )
  )

(defn batch-set-value [grid coords new-value]
  (reduce
   (fn [acc-grid {:keys [row col]}]
     (assoc-in acc-grid [row col] new-value))
   grid
   coords))

(defn count-ats [grid]
  (let [num-rows (count grid)
        num-cols (count (first grid))]

    (for [row (range num-rows)
          col (range num-cols)
          :let [val (at-ats grid col row)]
          :when (< val 4)]
      {:row row :col col :val val})))

(let [args *command-line-args*]
  (if (= 1 (count args))
    (let [grid (file-to-char-grid (first args))]
      (let [total (count-ats grid)]
        (println (str "Total: " (count total)))
        (let [big-mama
              (loop [grid (batch-set-value grid total \.)
                     total total
                     ats (count-ats grid)]
                (if (= (count ats) 0)
                  total
                  (let [new-total (into total ats)
                        new-grid (batch-set-value grid ats \.)
                        new-ats (count-ats new-grid)]
                    (recur new-grid new-total new-ats)
                    )
                  )
                )]
          (println (str "Total Total: " (count big-mama)))
        )))
    (println "Usage: clojure <script-name.clj> <input-file>"))
  )
