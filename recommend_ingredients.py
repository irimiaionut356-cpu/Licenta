from sklearn.metrics.pairwise import cosine_similarity
from sklearn.preprocessing import normalize
import pandas as pd
from sklearn.metrics import pairwise_distances

def get_ingredient_sim(df):
    matrix=df.pivot_table(index='product_id',columns='ingredient_id',values='content',fill_value=0)
    normalized_matrix = pd.DataFrame(normalize(matrix, axis=1),index=matrix.index,columns=matrix.columns)
    sim=cosine_similarity(normalized_matrix)
    return pd.DataFrame(sim,index=matrix.index,columns=matrix.index),matrix


def get_jaccard_sim(df):

    binary_matrix = df.copy()
    binary_matrix['present'] = binary_matrix['content'].fillna(0).apply(lambda x: 1 if x > 0 else 0)

    binary_matrix = binary_matrix.pivot_table(
        index='product_id',
        columns='ingredient_id',
        values='present',
        fill_value=0
    )


    binary_array = binary_matrix.to_numpy()

    distances = pairwise_distances(binary_array, metric='jaccard')
    similarity = 1 - distances

    return pd.DataFrame(similarity, index=binary_matrix.index, columns=binary_matrix.index), binary_matrix


def get_jaccard_sim_vector(df, target_product_id):
    grouped = df.groupby('product_id')['ingredient_id'].apply(set)
    target_ingredients = grouped[target_product_id]

    sim_scores = {}
    for pid, ing_set in grouped.items():
        if pid == target_product_id:
            continue
        intersection = len(target_ingredients & ing_set)
        union = len(target_ingredients | ing_set)
        sim_scores[pid] = intersection / union if union else 0.0
    return sim_scores

