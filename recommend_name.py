import pandas as pd

def normalize_name(s):
    return " ".join(sorted(s.lower().split()))

def levenshtein_dis(s1, s2):
    m, n = len(s1), len(s2)
    dp = [[0] * (n + 1) for _ in range(m + 1)]

    for i in range(m + 1):
        dp[i][0] = i
    for j in range(n + 1):
        dp[0][j] = j

    for i in range(1, m + 1):
        for j in range(1, n + 1):
            cost = 0 if s1[i - 1] == s2[j - 1] else 1
            dp[i][j] = min(
                dp[i - 1][j] + 1,
                dp[i][j - 1] + 1,
                dp[i - 1][j - 1] + cost
            )
    return dp[m][n]

def name_sim(s1, s2):
    s1_norm = normalize_name(s1)
    s2_norm = normalize_name(s2)
    dist = levenshtein_dis(s1_norm, s2_norm)
    max_len = max(len(s1_norm), len(s2_norm))
    if max_len == 0:
        return 1.0
    return 1 - dist / max_len

def get_name_sim(df):
    product_ids = df['product_id'].unique()
    name_dict = df.drop_duplicates('product_id').set_index('product_id')['name'].to_dict()
    name_sim_df = pd.DataFrame(index=product_ids, columns=product_ids)

    for i1 in product_ids:
        for i2 in product_ids:
            if i1 == i2:
                name_sim_df.loc[i1, i2] = 1.0
            else:
                name_sim_df.loc[i1, i2] = name_sim(name_dict[i1], name_dict[i2])
    return name_sim_df.astype(float)

def get_top(scanned_name, all_prod, top_n=3):
    scores = []
    for prod in all_prod:
        if not isinstance(prod, dict):
            print("ERROR: prod is not a dict:", prod)
        score = name_sim(scanned_name, prod['name'])
        scores.append((prod, score))
    scores.sort(key=lambda x: x[1], reverse=True)
    return scores[:top_n]

def get_name_sim_vector(target_name, candidates_df):
    sim_scores = {}
    for _, row in candidates_df.iterrows():
        pid = row['product_id']
        name = row['name']
        sim = name_sim(target_name, name)
        sim_scores[pid] = sim
    return sim_scores
