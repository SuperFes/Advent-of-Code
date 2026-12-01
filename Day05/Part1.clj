(defn- parse-int [s]
  (try (biginteger (clojure.string/trim s))
       (catch NumberFormatException _ nil)))

(defn- in-any-range?
  "Returns true if n is inclusive within any [start end] vector in ranges."
  [n ranges]
  (some (fn [[start end]] (<= start n end)) ranges))

(defn process-ranges [filepath]
  (let [content (slurp filepath)
        lines   (clojure.string/split-lines content)
        [range-lines rest] (split-with #(not (clojure.string/blank? %)) lines)
        available-lines    (drop 1 rest)]

    (let [
          ranges (vec (for [line range-lines
                            :let [parts (clojure.string/split line #"-")]]
                        (mapv parse-int parts)))

          available (vec (keep parse-int available-lines))

          overlapping (vec (filter #(in-any-range? % ranges) available))]

      [ranges available overlapping])))

(defn get-ranges [ranges]
  "Takes a vector of [start end] vectors and returns a sorted set
   of every unique integer contained within them. This did not work... reasonably."
  (into (sorted-set)
        (mapcat (fn [[start end]]
                  (range start (inc end)))
                ranges)))

(defn total-covered-count [ranges]
  (if (empty? ranges)
    0
    (let [
          sorted-ranges (sort-by first ranges)

          merged (reduce (fn [acc [curr-start curr-end]]
                           (let [[last-start last-end] (peek acc)]
                             (if (and last-end (<= curr-start (inc last-end)))
                               (assoc acc (dec (count acc))
                                      [last-start (max last-end curr-end)])
                               (conj acc [curr-start curr-end]))))
                         [(first sorted-ranges)]
                         (rest sorted-ranges))]

      (reduce (fn [total [start end]]
                (+ total (- (inc end) start)))
              0
              merged))))

(let [args *command-line-args*]
  (if (= 1 (count args))
    (let [[ranges available fresh] (process-ranges (first args))]
      (println (str "Fresh: " (count fresh)))
      (let [bigrange (total-covered-count ranges)]
        (println (str "Possible Fresh: " bigrange))
        )
      )
    (println "Usage: clojure <script-name.clj> <input-file>"))
  )
